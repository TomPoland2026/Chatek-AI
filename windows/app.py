"""Chatek AI for Windows, native Tkinter UI and offline Vosk speech."""
from __future__ import annotations
import json,os,queue,threading,time,zipfile,shutil,re
from pathlib import Path
import tkinter as tk
from tkinter import ttk,messagebox,filedialog
from common import *
from wake import WakeRules,NAMES,question_wait,more_command
from assistant import Assistant,Reply

MODEL_NAME="vosk-model-small-pl-0.22"
MODEL_URL="https://alphacephei.com/vosk/models/"+MODEL_NAME+".zip"
ROOT=data_dir("ChatekAI")
MODEL=ROOT/"models"/MODEL_NAME
def model_ready():return (MODEL/"am"/"final.mdl").is_file() and (MODEL/"conf"/"model.conf").is_file()
def download_model(report,stop):
    if model_ready():return
    base=MODEL.parent;base.mkdir(parents=True,exist_ok=True);archive=base/"model.download";temp=base/"model-extract"
    try:
        if temp.exists():shutil.rmtree(temp)
        with http_session().get(MODEL_URL,stream=True,timeout=(12,45)) as r:
            r.raise_for_status();total=int(r.headers.get("Content-Length",0));n=0;last=0
            with open(archive,"wb") as out:
                for chunk in r.iter_content(65536):
                    if stop.is_set():raise InterruptedError("Anulowano.")
                    out.write(chunk);n+=len(chunk)
                    if n>150*1024*1024:raise RuntimeError("Model przekracza dozwolony rozmiar")
                    pct=int(n*100/total) if total else n//(1024*1024)
                    if pct>=last+5:report(f"Pobieranie modelu: {pct}{'%' if total else ' MB'}");last=pct
        temp.mkdir()
        with zipfile.ZipFile(archive) as z:
            size=0
            for item in z.infolist():
                if stop.is_set():raise InterruptedError("Anulowano.")
                dest=(temp/item.filename).resolve()
                if not dest.is_relative_to(temp.resolve()):raise RuntimeError("Nieprawidłowe archiwum")
                size+=item.file_size
                if size>500*1024*1024:raise RuntimeError("Za duży model")
                if item.is_dir():dest.mkdir(parents=True,exist_ok=True)
                else:
                    dest.parent.mkdir(parents=True,exist_ok=True)
                    with z.open(item) as a, open(dest,"wb") as b:shutil.copyfileobj(a,b)
        extracted=temp/MODEL_NAME
        if not (extracted/"am"/"final.mdl").exists():raise RuntimeError("Niepełny model")
        if MODEL.exists():shutil.rmtree(MODEL)
        extracted.rename(MODEL)
    finally:
        archive.unlink(missing_ok=True)
        if temp.exists():shutil.rmtree(temp,ignore_errors=True)

class MicSession:
    def __init__(self,app,mode,config):
        self.app=app;self.config=config;self.mode=mode;self.rules=WakeRules(config["name"],config.get("aliases",""))
        self.stop_event=threading.Event();self.paused=threading.Event();self.capture=None;self.arm_until=0.;self.follow_until=0.;self.epoch=0
    def emit(self,fn,*args):self.app.bus.post(fn,self,*args)
    def report(self,s):self.emit(self.app.voice_status,s)
    def start(self):worker(self.run)
    def pause(self):
        self.paused.set();self.epoch+=1
        if self.capture:self.capture.pause()
    def resume(self,armed=False,follow=False):
        if self.stop_event.is_set():return
        self.arm_until=time.monotonic()+question_wait(self.config["wait"]) if armed else 0
        self.follow_until=time.monotonic()+30 if follow else 0
        self.epoch+=1
        if self.capture:self.capture.resume()
        self.paused.clear()
        if armed:self.report(f"Słucham pytania ({question_wait(self.config['wait'])} s)…")
        elif follow:self.report("Powiedz „więcej” lub wybrane imię.")
        else:self.report("Czekam na „"+self.config["name"]+"”…" if self.mode=="continuous" and self.config["require_name"] else "Mów — nasłuchuję.")
    def stop(self):
        self.stop_event.set();self.pause()
        if self.capture:self.capture.stop()
    def run(self):
        try:
            if not model_ready():
                with self.app.download_lock:
                    if not self.stop_event.is_set():download_model(self.report,self.stop_event)
            if self.stop_event.is_set():return
            self.report("Ładuję lokalny model mowy…")
            from vosk import Model,KaldiRecognizer,SetLogLevel
            SetLogLevel(-1);model=self.app.get_model(Model);general=KaldiRecognizer(model,16000);general.SetWords(True);focused=None
            try:
                grammar=self.rules.grammar(model)
                if grammar:focused=KaldiRecognizer(model,16000,grammar);focused.SetWords(True)
            except Exception:pass
            seg=Segmenter(self.config["gain"],self.config["sensitivity"],.8,15)
            self.capture=AudioCapture(device=self.config.get("device"));self.capture.start();self.resume()
            last_epoch=self.epoch;last_meter=0;last_clock=0;deadline_reported=False
            while not self.stop_event.is_set():
                if self.capture.error:raise RuntimeError(self.capture.error)
                if self.paused.is_set():time.sleep(.06);continue
                if last_epoch!=self.epoch:
                    last_epoch=self.epoch;seg.reset()
                try:raw,stamp=self.capture.frames.get(timeout=.15)
                except queue.Empty:continue
                now=time.monotonic()
                # Allow a question started inside the chosen window to finish.
                if self.arm_until and now>self.arm_until and (seg.start is None or seg.start>self.arm_until or now>self.arm_until+15):
                    self.arm_until=0;self.report("Czekam na „"+self.config["name"]+"”…")
                elif self.arm_until and now-last_clock>1:
                    last_clock=now;self.report("Słucham pytania ("+str(max(1,mathceil(self.arm_until-now)))+" s)…")
                result,level=seg.feed(raw,stamp)
                if now-last_meter>.15:last_meter=now;self.emit(self.app.meter,level)
                if not result:continue
                pcm,start,end,activity=result
                if self.paused.is_set() or self.stop_event.is_set():continue
                armed=self.arm_until>0 and start<=self.arm_until and time.monotonic()<=self.arm_until+15
                general.Reset();general.AcceptWaveform(pcm);res=json.loads(general.FinalResult());phrase=res.get("text","").strip()
                addressed,question=self.rules.parse(phrase)
                standalone=addressed and not question
                if not standalone and not addressed and not armed and self.mode=="continuous" and focused is not None and end-start<=2.85:
                    focused.Reset();focused.AcceptWaveform(pcm);f=json.loads(focused.FinalResult());standalone=self.rules.focused(res,f,end-start,activity)
                if standalone and self.mode=="continuous":
                    self.pause();self.emit(self.app.wake);continue
                if not phrase:continue
                if addressed and question:phrase=question
                elif self.mode=="continuous" and self.config["require_name"] and not armed and not (self.follow_until>time.monotonic() and more_command(phrase)):continue
                self.pause();self.emit(self.app.heard,phrase)
                if self.mode=="once":return
        except InterruptedError:pass
        except Exception as e:self.emit(self.app.voice_error,str(e))
        finally:
            if self.capture:self.capture.stop()
            self.emit(self.app.voice_ended)
def mathceil(n):
    import math
    return math.ceil(n)
class Chatek:
    def __init__(self,root):
        self.root=root;root.title("Chatek AI 1.1 • Windows");root.geometry("1040x760");root.minsize(850,590);rich_style(root)
        self.settings=Settings(ROOT/"settings.json",{"name":"Busia","aliases":"","city":"Łódź","wait":20,"gain":6.0,"sensitivity":95,"online":True,"english":True,"require_name":True,"read":True,"read_typed":False,"volume":0.95,"rate":175,"pinned":"","device_label":"Domyślny mikrofon"})
        self.bus=UiBus(root);self.speaker=Speaker(self.bus,self.tts_error);self.engine=Assistant(ROOT);self.session=None;self.model=None;self.model_lock=threading.Lock();self.download_lock=threading.Lock();self.speaking=False;self.busy=False;self.last=None;self.closing=False;self.request=0
        self.history=[]
        try:self.history=json.loads((ROOT/"history.json").read_text(encoding="utf-8"))
        except (OSError,ValueError):pass
        if not isinstance(self.history,list):self.history=[]
        self.history=[m for m in self.history if isinstance(m,dict) and m.get("role") in ("user","assistant") and isinstance(m.get("text"),str)]
        previous=next((m for m in reversed(self.history) if m["role"]=="assistant"),None)
        if previous:self.last=Reply(previous["text"],[tuple(x) for x in previous.get("sources",[])],previous.get("detail",""))
        self.v={};self.devices=[]
        self.build();self.refresh_devices();self.render_history()
        root.protocol("WM_DELETE_WINDOW",self.close)
    def get_model(self,cls):
        with self.model_lock:
            if self.model is None:self.model=cls(str(MODEL))
            return self.model
    def var(self,k,cls):
        x=cls(value=self.settings.values[k]);self.v[k]=x;return x
    def build(self):
        outer=ttk.Frame(self.root,padding=18);outer.pack(fill="both",expand=True)
        header=ttk.Frame(outer);header.pack(fill="x")
        ttk.Label(header,text="Chatek AI",style="Header.TLabel").pack(side="left")
        ttk.Label(header,text="Twój asystent głosowy i tekstowy",style="Muted.TLabel").pack(side="left",padx=15)
        ttk.Checkbutton(header,text="Internet",variable=self.var("online",tk.BooleanVar),command=self.save).pack(side="right")
        tabs=ttk.Notebook(outer);tabs.pack(fill="both",expand=True,pady=(15,10))
        chat=ttk.Frame(tabs,padding=14);tabs.add(chat,text="  Rozmowa  ");chat.rowconfigure(2,weight=1);chat.columnconfigure(0,weight=1)
        panel=ttk.Frame(tabs,padding=16);tabs.add(panel,text="  Ustawienia  ")
        upper=ttk.Frame(chat);upper.grid(row=0,column=0,columnspan=2,sticky="ew",pady=(0,8))
        ttk.Label(upper,text="W czym mogę Ci pomóc?",style="Title.TLabel").pack(side="left")
        ttk.Button(upper,text="Eksport historii",command=self.export).pack(side="right")
        ttk.Button(upper,text="Wyczyść historię",command=self.clear).pack(side="right",padx=6)
        top=ttk.Frame(chat);top.grid(row=1,column=0,sticky="ew",pady=(0,8))
        for txt,cmd in [("Pogoda",lambda:self.ask("pogoda")),("Wiadomości",lambda:self.ask("wiadomości z Polski")),("Ciekawostka",lambda:self.ask("ciekawostka dnia")),("Moneta",lambda:self.ask("rzuć monetą")),("Więcej",lambda:self.ask("więcej"))]:
            ttk.Button(top,text=txt,command=cmd).pack(side="left",padx=(0,5))
        self.transcript=text_widget(chat,state="disabled",spacing1=3,spacing3=5);self.transcript.grid(row=2,column=0,sticky="nsew");scroll=ttk.Scrollbar(chat,command=self.transcript.yview);scroll.grid(row=2,column=1,sticky="ns");self.transcript.configure(yscrollcommand=scroll.set)
        self.transcript.tag_configure("user",foreground="#91c6ff",font=("Segoe UI",10,"bold"));self.transcript.tag_configure("assistant",foreground=ACCENT,font=("Segoe UI",10,"bold"));self.transcript.tag_configure("link",foreground="#8ad2ff",underline=True)
        request=ttk.Frame(chat);request.grid(row=3,column=0,columnspan=2,sticky="ew",pady=(10,0));request.columnconfigure(0,weight=1)
        self.input=ttk.Entry(request);self.input.grid(row=0,column=0,sticky="ew");self.input.bind("<Return>",lambda e:self.send())
        self.send_btn=ttk.Button(request,text="Wyślij",style="Accent.TButton",command=self.send);self.send_btn.grid(row=0,column=1,padx=(8,0))
        action=ttk.Frame(chat);action.grid(row=4,column=0,columnspan=2,sticky="ew",pady=(9,0))
        self.mic_btn=ttk.Button(action,text="🎙 Pytanie",command=lambda:self.start_voice("once"));self.mic_btn.pack(side="left")
        self.listen_btn=ttk.Button(action,text="▶ Asystent",style="Accent.TButton",command=lambda:self.start_voice("continuous"));self.listen_btn.pack(side="left",padx=6)
        ttk.Button(action,text="■ Zatrzymaj",command=self.stop_voice).pack(side="left")
        ttk.Button(action,text="Odczytaj odpowiedź",command=self.read_last).pack(side="right")
        ttk.Label(panel,text="Dostosuj asystenta",style="Title.TLabel").pack(anchor="w",pady=(0,8))
        ttk.Label(panel,text="Wybierz imię, mikrofon, głos i źródła odpowiedzi.",style="Muted.TLabel").pack(anchor="w",pady=(0,12))
        ttk.Button(panel,text="Zapisz ustawienia",style="Accent.TButton",command=self.save).pack(side="bottom",fill="x",pady=(12,0))
        canvas=tk.Canvas(panel,width=620,height=200,bg=BG,highlightthickness=0);canvas.pack(side="left",fill="both",expand=True)
        sb=ttk.Scrollbar(panel,command=canvas.yview);sb.pack(side="right",fill="y");canvas.configure(yscrollcommand=sb.set)
        fields=ttk.Frame(canvas);window=canvas.create_window(0,0,anchor="nw",window=fields);fields.columnconfigure(0,weight=1)
        fields.bind("<Configure>",lambda e:canvas.configure(scrollregion=canvas.bbox("all")));canvas.bind("<Configure>",lambda e:canvas.itemconfigure(window,width=e.width))
        canvas.bind("<Enter>",lambda e:canvas.bind_all("<MouseWheel>",lambda x:canvas.yview_scroll(int(-x.delta/120),"units")));canvas.bind("<Leave>",lambda e:canvas.unbind_all("<MouseWheel>"))
        row=0
        def label(t):
            nonlocal row;ttk.Label(fields,text=t).grid(row=row,column=0,sticky="w",pady=(9,2));row+=1
        def combo(k,values,readonly=False):
            nonlocal row
            cb=ttk.Combobox(fields,textvariable=self.var(k,tk.StringVar),values=values,state="readonly" if readonly else "normal",width=25);cb.grid(row=row,column=0,sticky="ew");row+=1;return cb
        label("Imię / hasło wywołania");combo("name",list(NAMES))
        label("Dodatkowe warianty (przecinki)");ttk.Entry(fields,textvariable=self.var("aliases",tk.StringVar),width=25).grid(row=row,column=0,sticky="ew");row+=1
        label("Czas na pytanie po „Słucham”");self.wait_caption=tk.StringVar()
        def slider(k,lo,hi,caption,fmt):
            nonlocal row
            v=self.var(k,tk.DoubleVar);label_var=tk.StringVar(value=fmt(v.get()))
            ttk.Label(fields,textvariable=label_var,style="Muted.TLabel").grid(row=row,column=0,sticky="w");row+=1
            ttk.Scale(fields,from_=lo,to=hi,variable=v,command=lambda x:label_var.set(fmt(float(x)))).grid(row=row,column=0,sticky="ew");row+=1
        slider("wait",5,120,"",lambda x:f"{round(x)} s")
        label("Wzmocnienie i czułość");slider("gain",.5,16,"",lambda x:f"Wzmocnienie: {x:.1f}×");slider("sensitivity",0,100,"",lambda x:f"Czułość: {round(x)}%")
        label("Mikrofon");self.device_combo=combo("device_label",["Domyślny mikrofon"],True)
        ttk.Button(fields,text="Odśwież urządzenia",command=self.refresh_devices).grid(row=row,column=0,sticky="ew",pady=(4,0));row+=1
        label("Głośność lektora");slider("volume",0,1,"",lambda x:f"{round(x*100)}%")
        for k,t in [("require_name","Wymagaj wybranego imienia"),("read","Czytaj odpowiedzi głosowe"),("read_typed","Czytaj też odpowiedzi pisane"),("english","Szukaj w Wikipedii EN")]:
            ttk.Checkbutton(fields,text=t,variable=self.var(k,tk.BooleanVar)).grid(row=row,column=0,sticky="w");row+=1
        label("Domyślne miasto");ttk.Entry(fields,textvariable=self.var("city",tk.StringVar),width=24).grid(row=row,column=0,sticky="ew");row+=1
        label("Przypięta strona (opcjonalnie)");ttk.Entry(fields,textvariable=self.var("pinned",tk.StringVar),width=24).grid(row=row,column=0,sticky="ew");row+=1
        status=ttk.Frame(outer);status.pack(fill="x");self.status=tk.StringVar(value="Gotowy • mikrofon wyłączony");ttk.Label(status,textvariable=self.status,style="Muted.TLabel",wraplength=730).pack(side="left",fill="x",expand=True)
        self.level=ttk.Progressbar(status,length=100,maximum=100);self.level.pack(side="right")
    def refresh_devices(self):
        self.devices=list_microphones();choices=["Domyślny mikrofon"]+[a for a,_ in self.devices];self.device_combo.configure(values=choices)
        if self.v["device_label"].get() not in choices:self.v["device_label"].set(choices[0])
    def config(self):
        v=dict(self.settings.values);v.update({k:x.get() for k,x in self.v.items()})
        v["name"]=v["name"].strip() or "Chatek";v["wait"]=question_wait(round(v["wait"]));v["sensitivity"]=round(v["sensitivity"]);v["gain"]=float(v["gain"]);v["device"]=next((i for a,i in self.devices if a==v["device_label"]),None)
        return v
    def save(self):
        c=self.config();c.pop("device",None);self.settings.save(**c)
        if self.session:
            self.session.config["wait"]=c["wait"]
            self.status.set("Ustawienia zapisane. Nowa długość okna od kolejnego wywołania; imię i mikrofon od ponownego nasłuchu.")
        else:self.status.set("Ustawienia zapisane.")
    def voice_status(self,session,txt):
        if self.session is session:self.status.set(txt)
    def meter(self,session,level):
        if self.session is session:self.level["value"]=level
    def tts_error(self,txt):
        if not self.closing:self.status.set(txt)
    def start_voice(self,mode):
        if self.busy or self.speaking:return
        if self.session:self.stop_voice()
        c=self.config()
        if not model_ready() and not messagebox.askyesno("Lokalny model mowy","Pobrać polski model Vosk (ok. 51 MB)? Po pobraniu rozpoznawanie głosu działa offline."):return
        self.session=MicSession(self,mode,c);self.status.set("Uruchamiam mikrofon…");self.session.start()
    def stop_voice(self):
        if self.session:self.session.stop();self.session=None
        self.level["value"]=0;self.status.set("Mikrofon wyłączony.")
    def voice_error(self,session,txt):
        if self.session is session:self.status.set("Błąd mikrofonu: "+txt[:180]);self.session=None;self.level["value"]=0
    def voice_ended(self,session):
        # One-shot recognition posts its question before exiting; ask() detaches it.
        if self.session is session and self.session.stop_event.is_set():self.session=None;self.level["value"]=0
    def wake(self,session):
        if self.session is not session or self.busy:return
        self.status.set("Usłyszano imię — Słucham…");self.speaking=True
        def ready():
            self.speaking=False
            self.root.after(180,lambda:session.resume(armed=True) if self.session is session and not self.busy else None)
        self.speaker.say("Słucham.","pl",self.config()["volume"],done=ready)
    def heard(self,session,q):
        if self.session is not session:return
        if session.mode=="once":self.session=None
        self.ask(q,spoken=True)
    def send(self):
        q=self.input.get().strip()
        if q and not self.busy and not self.speaking:self.input.delete(0,"end");self.ask(q)
    def render_history(self):
        self.transcript.configure(state="normal");self.transcript.delete("1.0","end")
        if not self.history:self.transcript.insert("end","Cześć! Wybierz imię i włącz Asystent albo wpisz pytanie.\n\n","assistant")
        for i,m in enumerate(self.history[-100:]):
            self.transcript.insert("end",("Ty" if m["role"]=="user" else self.config()["name"])+"\n","user" if m["role"]=="user" else "assistant");self.transcript.insert("end",m["text"]+"\n")
            for j,(title,url) in enumerate(m.get("sources",[])):
                tag=f"source_{i}_{j}";self.transcript.insert("end","↗ "+title[:120]+"\n",("link",tag));self.transcript.tag_bind(tag,"<Button-1>",lambda e,u=url:open_link(u))
            self.transcript.insert("end","\n")
        self.transcript.configure(state="disabled");self.transcript.see("end")
    def ask(self,q,spoken=False):
        if self.busy or self.speaking or not q.strip():return
        c=self.config();rules=WakeRules(c["name"],c["aliases"]);found,rest=rules.parse(q)
        if found:q=rest or c["name"]
        if normalize(q) in ("wylacz asystenta","zatrzymaj nasluch","zakoncz rozmowe"):
            self.stop_voice();return
        self.busy=True;self.request+=1;token=self.request
        if self.session:self.session.pause()
        self.history.append({"role":"user","text":q});self.render_history();self.status.set("Szukam odpowiedzi…");self.send_btn.state(["disabled"])
        snapshot=list(self.history);last=self.last
        def task():
            try:reply=self.engine.respond(q,c,snapshot,last)
            except Exception as e:reply=Reply("Nie udało się odpowiedzieć: "+str(e)[:160])
            self.bus.post(self.answer,token,q,reply,c,spoken)
        worker(task)
    def answer(self,token,q,reply,c,spoken):
        if token!=self.request or self.closing:return
        self.last=reply;self.history.append({"role":"assistant","text":reply.text,"sources":reply.sources,"query":q,"detail":reply.detail})
        self.history=self.history[-1000:];atomic_json(ROOT/"history.json",self.history);self.render_history();self.busy=False;self.send_btn.state(["!disabled"]);self.status.set("Odpowiedź gotowa.")
        follow=bool(reply.detail)
        s=self.session
        def resume():
            self.speaking=False
            if self.session is s and s is not None:s.resume(follow=follow)
        if c["read"] and (spoken or c["read_typed"]):
            self.speaking=True;self.status.set("Czytam odpowiedź…");self.speaker.say(reply.text+(" Mam więcej informacji. Powiedz więcej." if follow else ""),"pl",c["volume"],c["rate"],done=resume)
        else:resume()
    def read_last(self):
        if not self.last or self.busy or self.speaking:return
        s=self.session
        if s:s.pause()
        self.speaking=True
        def done():
            self.speaking=False
            if s and self.session is s:s.resume()
        self.speaker.say(self.last.text,"pl",self.config()["volume"],done=done)
    def export(self):
        path=filedialog.asksaveasfilename(defaultextension=".txt",filetypes=[("Tekst","*.txt")],initialfile="chatek-historia.txt")
        if path:Path(path).write_text("\n\n".join(f"{m['role']}: {m['text']}\n"+"\n".join(u for _,u in m.get("sources",[])) for m in self.history),encoding="utf-8")
    def clear(self):
        if messagebox.askyesno("Historia","Usunąć lokalną historię rozmów?"):
            self.history=[];self.last=None;atomic_json(ROOT/"history.json",[]);self.render_history()
    def close(self):
        self.closing=True;self.stop_voice();self.speaker.close();self.bus.close();self.root.destroy()
if __name__=="__main__":
    root=tk.Tk();app=Chatek(root);root.mainloop()

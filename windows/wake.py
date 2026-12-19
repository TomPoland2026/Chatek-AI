"""Offline wake-word recognition rules and bounded question window."""
import re
import json
from common import normalize

NAMES={
"Chatek":["Chatku","Czatku","Czatek","Chat ek","Czat ek","Chatek AI","Czatek AI","Czat","Czadek","Chadek","Chatka","Chatkę","Czad ek","Czat ku"],
"Busia":["Busiu","Buzia","Buziu","Bu sia","Bu zia","Busja","Buzja","Busza","Buzie","Buzi","Busie","Bozia","Bozie"],
"Ania":["Aniu","Anka"],"Basia":["Basiu"],"Kasia":["Kasiu"],"Ola":["Olu"],"Zosia":["Zosiu"],"Maja":["Maju"],"Lena":["Leno"],"Nina":["Nino"],"Kaja":["Kaju"],"Ada":["Ado"],"Ala":["Alu"],"Julka":["Julko"],"Tosia":["Tosiu"],"Hania":["Haniu"],"Iga":["Igo"],"Pola":["Polu"],"Luna":["Luno"],"Emma":["Emmo","Ema"],"Zuzia":["Zuziu"],"Mila":["Milo"],"Sara":["Saro"],"Nela":["Nelo"],"Kuba":["Kubo"],"Olek":["Olku"],"Antek":["Antku"],"Tomek":["Tomku"],"Franek":["Franku"],"Maks":["Maksie","Max"],"Alex":["Aleks","Aleksie"],"Jarvis":["Jarwis","Dżarwis","Jar wis","Jar wisi","Jar visa"],"Alexa":["Aleksa"],"Aria":["Ario"],"Nora":["Noro"],"Wiki":["Viki","Wika"]}
HELLOS=["hej","halo","ok","hey","cześć","witaj"]
def phonetic(s):
    return normalize(s).replace("rz","z").replace("ch","h").replace("ph","f").replace("v","w").replace(" ","")
def edit(a,b):
    row=list(range(len(b)+1))
    for i,c in enumerate(a,1):
        nextrow=[i]
        for j,d in enumerate(b,1):nextrow.append(min(nextrow[-1]+1,row[j]+1,row[j-1]+(c!=d)))
        row=nextrow
    return row[-1]
class WakeRules:
    def __init__(self,name,aliases=""):
        self.name=name.strip() or "Chatek"
        known=next((v for k,v in NAMES.items() if normalize(k)==normalize(self.name)),[])
        self.forms=list(dict.fromkeys([self.name,*known,*[x.strip() for x in re.split(r"[,;\n]",aliases) if len(x.strip())>=2]]))
        self.normal=sorted(set(map(normalize,self.forms)),key=lambda x:(len(x.split()),len(x)),reverse=True)
    def parse(self,text):
        original=text.strip();words=list(re.finditer(r"[^\W_]+",original,re.UNICODE));parts=[normalize(m.group()) for m in words]
        offset=1 if len(parts)>1 and parts[0] in list(map(normalize,HELLOS)) else 0
        tail=" ".join(parts[offset:])
        for form in self.normal:
            if tail==form or tail.startswith(form+" "):
                idx=offset+len(form.split())-1
                return True,original[words[idx].end():].lstrip(" ,.!?:;–—-")
        for form in self.normal:
            f=phonetic(form)
            if len(f)<4:continue
            for n in range(1,min(4,len(parts)-offset)+1):
                if phonetic(" ".join(parts[offset:offset+n]))==f:
                    return True,original[words[offset+n-1].end():].lstrip(" ,.!?:;–—-")
        return False,original
    def grammar(self,model):
        items=set()
        for f in self.forms:
            f=re.sub(r"[^\w ]+"," ",f.lower()).strip()
            if not f or not all(model.vosk_model_find_word(w)>=0 for w in f.split()):continue
            items.add(f)
            for greet in HELLOS:
                if model.vosk_model_find_word(greet)>=0:items.add(greet+" "+f)
        if not items:return None
        return json.dumps(sorted(items|{"[unk]"}),ensure_ascii=False)
    def _nohello(self,s):
        n=normalize(s);parts=n.split()
        if len(parts)>1 and parts[0] in list(map(normalize,HELLOS)):return " ".join(parts[1:])
        return n
    def _conf(self,result):
        words=result.get("result") or []
        if not result.get("text"):return 0.0
        if not words:return 1.0
        if normalize(words[0].get("word","")) in list(map(normalize,HELLOS)):words=words[1:]
        return min((float(w.get("conf",1)) for w in words),default=1)
    def focused(self,general,restricted,span,frames):
        if not .13<=span<=2.85 or frames<2:return False
        full=general.get("text","");normal=self._nohello(full);ordinary=self._conf(general);selected=normalize(self.name)
        text=restricted.get("text","");found,question=self.parse(text)
        if not found or question or "[unk]" in text:return False
        output=self._nohello(text)
        words=restricted.get("result") or []
        if not words:return False
        duration=float(words[-1].get("end",0))-float(words[0].get("start",0))
        if not .13<=duration<=2.65:return False
        p=phonetic(normal)
        plausible=not normal or any(p==phonetic(f) or len(p)>=4 and len(phonetic(f))>=4 and edit(p,phonetic(f))<=1 for f in self.forms)
        special=(selected=="busia" and ((normal=="usa" and ordinary<.60) or normal=="uslug" or normal=="busha" and ordinary<.80 or normal=="burza" and ordinary<.60)) or (selected in ("chatek","chatek ai") and normal in ("kate","ciotek") and ordinary<.85) or(selected=="luna" and (normal=="zl a" and ordinary<.80 or normal=="a" and normalize(full)!=normal and ordinary<.85))
        weak=bool(normal) and len(normal.split())<=2 and ordinary<.62
        if not (plausible or special or weak):return False
        confidence=[float(w.get("conf",0)) for w in words];avg=sum(confidence)/len(confidence)
        usa=selected=="busia" and normal=="usa" and ordinary<.60 and output in ("busza","buzia")
        if min(confidence)<(.54 if usa else .60):return False
        if usa:return avg>=.55 and .25<=duration<=.95
        if selected=="busia" and normal=="uslug":return output in ("busza","buzia") and avg>=.73 and .20<=duration<=.95
        return avg>=(.88 if not normal else .74 if special else .75 if plausible else .88)

def question_wait(seconds):
    try:return max(5,min(120,int(seconds)))
    except (ValueError,TypeError):return 20

def more_command(s):
    return normalize(s) in {"wiecej","powiedz wiecej","opowiedz wiecej","wiecej informacji","czytaj dalej","kontynuuj","podaj wiecej","rozwin","rozwin odpowiedz","co jeszcze","masz wiecej informacji"}


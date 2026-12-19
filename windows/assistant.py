"""Rule-based Chatek desktop information engine. No generative model or API key."""
from __future__ import annotations
import ast,datetime as dt, math,operator as op,random,re,urllib.parse,unicodedata,xml.etree.ElementTree as ET
from dataclasses import dataclass,field
from pathlib import Path
from common import normalize,http_session,translate,atomic_json
import json
@dataclass
class Reply:
    text:str
    sources:list[tuple[str,str]]=field(default_factory=list)
    detail:str=""

OPS={ast.Add:op.add,ast.Sub:op.sub,ast.Mult:op.mul,ast.Div:op.truediv,ast.FloorDiv:op.floordiv,ast.Mod:op.mod,ast.Pow:op.pow,ast.USub:op.neg,ast.UAdd:op.pos}
def calculate(expression):
    v=expression.replace("×","*").replace("÷","/").replace(",",".").replace("^","**").replace("−","-").strip()
    v=re.sub(r"\b(?:policz|oblicz|ile to|ile jest)\b","",v,flags=re.I).strip()
    for a,b in (("plus","+"),("minus","-"),("razy","*"),("podzielić przez","/"),("podzielic przez","/")):v=v.replace(a,b)
    match=re.fullmatch(r"\s*(-?\d+(?:\.\d+)?)\s*(?:%|procent)\s*z\s*(-?\d+(?:\.\d+)?)\s*",v)
    if match:return float(match[1])*float(match[2])/100
    if len(v)>120 or not re.fullmatch(r"[\d.\s+*/%()-]+",v):raise ValueError("To nie jest działanie")
    def rec(n,depth=0):
        if depth>20:raise ValueError("Za złożone")
        if isinstance(n,ast.Constant) and type(n.value) in (float,int):r=n.value
        elif isinstance(n,ast.UnaryOp) and type(n.op) in OPS:r=OPS[type(n.op)](rec(n.operand,depth+1))
        elif isinstance(n,ast.BinOp) and type(n.op) in OPS:
            a,b=rec(n.left,depth+1),rec(n.right,depth+1)
            if isinstance(n.op,ast.Pow) and abs(b)>12:raise ValueError("Potęga zbyt duża")
            r=OPS[type(n.op)](a,b)
        else:raise ValueError("Niedozwolone działanie")
        if isinstance(r,complex) or not math.isfinite(r) or abs(r)>1e100:raise ValueError("Wynik poza zakresem")
        return r
    return rec(ast.parse(v,mode="eval").body)

STOP={"co","czy","jaki","jaka","jakie","jest","sa","mi","prosze","powiedz","opowiedz","o","na","w","z","do","podaj","znajdz","sprawdz","ile","kto","sie","to","informacje","wiecej"}
def keywords(query):return [w for w in normalize(query).split() if len(w)>2 and w not in STOP]
def paragraphs(text,query,limit=5):
    text="".join(ch for ch in text if unicodedata.category(ch)!="Cf")
    text=re.sub(r"\[\s*\d+(?:\s*[,–-]\s*\d+)*\s*\]","",text)
    # Omit parenthesized multilingual spelling lists in article introductions.
    text=re.sub(r"\([^()]{0,160}\)",lambda m:"" if any(ch.isalpha() and "LATIN" not in unicodedata.name(ch,"") for ch in m.group()) else m.group(),text)
    chunks=[re.sub(r"\s+"," ",p).strip() for p in re.split(r"[\n]+|(?<=[.!?])\s+(?=[A-ZĄĆĘŁŃÓŚŹŻ])",text) if len(p.strip())>40]
    terms=keywords(query)
    scored=sorted(enumerate(chunks),key=lambda tup:(sum(1 for w in terms if w in normalize(tup[1])), -tup[0]),reverse=True)
    chosen=sorted(scored[:limit],key=lambda t:t[0])
    return "\n".join(p for _,p in chosen)[:3600]

def clean_query(q):
    q=re.sub(r"(?i)^(?:powiedz mi|opowiedz mi|opowiedz|powiedz|znajdź|wyszukaj|podaj informacje|podaj|sprawdź)\s+","",q.strip())
    q=re.sub(r"(?i)^(?:o|informacje o)\s+","",q)
    return q.rstrip(" ?!.")

SIGNS=["baran","byk","bliźnięta","rak","lew","panna","waga","skorpion","strzelec","koziorożec","wodnik","ryby"]
HORO=["Skup się na spokojnym rozplanowaniu dnia.","Znajdź czas na rozmowę i odpoczynek.","Warto dziś dokończyć zaczęte sprawy.","Drobny krok może pomóc osiągnąć cel.","Zachowaj cierpliwość i otwartość na pomysły.","Zrób coś, co sprawia Ci przyjemność."]

class Assistant:
    def __init__(self,storage:Path):
        self.storage=Path(storage);self.storage.mkdir(exist_ok=True,parents=True);self.notes_path=self.storage/"personal.json";self.daily_path=self.storage/"daily_fact.json";self.session=None;self.units={}
        try:self.personal=json.loads(self.notes_path.read_text(encoding="utf-8"))
        except (OSError,ValueError):self.personal={}
    def _s(self):
        if self.session is None:self.session=http_session()
        return self.session
    def _json(self,url,params):
        r=self._s().get(url,params=params,timeout=(8,18));r.raise_for_status();return r.json()
    def _local(self,q,settings):
        n=normalize(q);name=settings.get("name","Chatek");user=self.personal.get("user","")
        if n in ("czesc","hej","siema","witaj","dzien dobry","dobry wieczor",normalize(name)):return Reply("Cześć"+(", "+user if user else "")+"! W czym mogę pomóc?")
        if n in ("jak masz na imie","jak sie nazywasz","kim jestes"):return Reply("Mam na imię "+name+". Jestem lokalnym asystentem.")
        if n in ("jak sie masz","co slychac","co u ciebie"):return Reply("Wszystko działa. W czym mogę pomóc?")
        if n in ("dziekuje","dzieki","super"):return Reply("Nie ma za co!")
        if n in ("ktora godzina","ktora jest godzina","jaka jest godzina","czas"):return Reply("Jest "+dt.datetime.now().strftime("%H:%M")+".")
        if n in ("jaka jest data","jaka data","jaki dzis dzien","jaka dzisiaj data"):return Reply("Dzisiaj jest "+dt.date.today().strftime("%d.%m.%Y")+".")
        if n in ("co potrafisz","pomoc","funkcje"):return Reply("Odpowiadam na pytania, szukam w polskiej i angielskiej Wikipedii oraz internecie, czytam strony, podaję pogodę, wiadomości, liczę, rzucam monetą i zapisuję notatki. Powiedz „więcej”, by rozwinąć odpowiedź.")
        m=re.match(r"(?i)^(?:mam na imię|nazywam się|mów do mnie)\s+(.+)$",q.strip())
        if m:
            self.personal["user"]=m[1][:60];atomic_json(self.notes_path,self.personal);return Reply("Miło mi, "+self.personal["user"]+"!")
        if n in ("jak mam na imie","jak sie nazywam"):return Reply("Masz na imię "+user+"." if user else "Nie znam jeszcze Twojego imienia.")
        m=re.match(r"(?i)^(?:zanotuj|zapisz notatkę|notatka|dodaj zadanie|zadanie|dodaj do listy zakupów|muszę kupić)[:\s]+(.+)$",q.strip())
        if m:
            prefix=normalize(m[1]);key="notes" if not any(w in n for w in ("zadanie","zakupow","musze kupic")) else "tasks" if "zadanie" in n else "shopping"
            self.personal.setdefault(key,[]).append(m[1][:500]);atomic_json(self.notes_path,self.personal);return Reply("Zapisane: "+m[1])
        for key,commands in {"notes":["notatki","moje notatki","przeczytaj notatki"],"tasks":["zadania","lista zadan","moje zadania"],"shopping":["lista zakupow","co mam kupic","moja lista zakupow"]}.items():
            if n in commands:return Reply("\n".join(f"{i+1}. {a}" for i,a in enumerate(self.personal.get(key,[]))) or "Lista jest pusta.")
        if "monet" in n or n=="orzel czy reszka":
            count_match=re.search(r"\b(\d{1,2})\s*razy",n);count=min(100,max(1,int(count_match[1]))) if count_match else 1
            heads=sum(random.SystemRandom().randrange(2) for _ in range(count));return Reply(("Orzeł!" if heads else "Reszka!") if count==1 else f"Orzeł: {heads}, reszka: {count-heads}.")
        if "horoskop" in n:
            which=[s for s in SIGNS if normalize(s) in n] or SIGNS;date=dt.date.today();out=[]
            for sign in which:out.append(sign.capitalize()+": "+random.Random(str(date)+sign).choice(HORO))
            return Reply("Horoskop rozrywkowy na "+date.strftime("%d.%m.%Y")+"\n"+"\n".join(out))
        if re.search(r"[0-9]\s*[+*/^%×÷−-]",q) or re.match(r"(?i)^(policz|oblicz|ile to)",q) and re.search(r"\d",q) or any(x in n.split() for x in ("plus","minus","razy","procent")) and re.search(r"\d",q):
            try:return Reply("Wynik: "+format(calculate(q),".12g"))
            except Exception:
                if re.fullmatch(r"[\d\s+*/^%×÷−.,()-]+",q):return Reply("Nie można obliczyć tego działania.")
        return None
    def wiki(self,query,lang="pl"):
        url="https://"+lang+".wikipedia.org/w/api.php"
        props={"action":"query","prop":"extracts|info|pageprops","explaintext":1,"exchars":7000,"inprop":"url","format":"json","formatversion":2}
        # Always try the actual article title first, including redirects. Search relevance alone
        # can pick similarly named clubs/historical countries ahead of a city/country.
        if len(query)<=150 and "|" not in query:
            try:
                direct=self._json(url,{**props,"titles":query,"redirects":1}).get("query",{}).get("pages",[])
                direct=[p for p in direct if not p.get("missing") and "disambiguation" not in p.get("pageprops",{}) and len(p.get("extract",""))>70]
                if direct:return direct
            except Exception:pass
        payload=self._json(url,{**props,"generator":"search","gsrsearch":query,"gsrlimit":6})
        pages=[p for p in payload.get("query",{}).get("pages",[]) if "disambiguation" not in p.get("pageprops",{})]
        query_norm=normalize(query);terms=keywords(query)
        def rank(page):
            title=normalize(page.get("title",""))
            exact=100 if title==query_norm else 0
            overlap=sum(4 for word in terms if word in title)
            stem=sum(2 for word in terms if len(word)>=4 and word[:-1] in title)
            prefix=10 if title.startswith(query_norm+" ") else 0
            length_penalty=min(5,max(0,len(title.split())-len(query_norm.split())))
            return (exact+overlap+stem+prefix-length_penalty,-page.get("index",999))
        return sorted(pages,key=rank,reverse=True)
    def wikidata_fact(self,page,query):
        n=normalize(query);prop="P1082" if any(x in n for x in ("ludnosc","mieszkanc","populacj","ile ludzi","ile osob")) else "P2046" if any(x in n for x in ("powierzchni","obszar")) else None
        entity=page.get("pageprops",{}).get("wikibase_item")
        if not prop or not entity:return None
        try:
            item=self._json("https://www.wikidata.org/w/api.php",{"action":"wbgetentities","ids":entity,"props":"claims","format":"json"})["entities"][entity]["claims"][prop]
            values=[]
            for claim in item:
                if claim.get("rank")=="deprecated":continue
                data=claim.get("mainsnak",{}).get("datavalue",{}).get("value",{})
                amount=float(data.get("amount","nan"));unit=data.get("unit","")
                if not math.isfinite(amount):continue
                if prop=="P1082" and unit!="1":continue
                if prop=="P2046":
                    identifier=unit.rsplit("/",1)[-1]
                    if not re.fullmatch(r"Q\d+",identifier):continue
                    if identifier not in self.units:
                        labels=self._json("https://www.wikidata.org/w/api.php",{"action":"wbgetentities","ids":identifier,"props":"labels","languages":"en","format":"json"})
                        self.units[identifier]=labels.get("entities",{}).get(identifier,{}).get("labels",{}).get("en",{}).get("value","").lower()
                    label=self.units[identifier]
                    if label in ("square kilometre","square kilometer"):pass
                    elif label in ("square metre","square meter"):amount/=1e6
                    elif label=="hectare":amount/=100
                    elif label=="square mile":amount*=2.589988110336
                    else:continue
                date=""
                for qual in claim.get("qualifiers",{}).get("P585",[]):
                    date=qual.get("datavalue",{}).get("value",{}).get("time","")[1:5] or date
                values.append((date,claim.get("rank")=="preferred",amount))
            if not values:return None
            date,_,amount=sorted(values,reverse=True)[0]
            text=f"{page['title']}: "+(f"{round(amount):,}".replace(","," ")+" mieszkańców" if prop=="P1082" else f"{amount:,.2f}".replace(","," ").replace(".",",")+" km²")+(f" (dane za {date} r.)." if date else " (data niepodana).")
            return Reply(text,[(page["title"],page.get("fullurl","https://pl.wikipedia.org/wiki/"+urllib.parse.quote(page["title"]))),("Wikidane · "+entity,"https://www.wikidata.org/wiki/"+entity)],page.get("extract","")[:5000])
        except Exception:return None
    def page(self,url,query):
        from bs4 import BeautifulSoup
        if not url.startswith(("https://","http://")):raise ValueError("Adres musi być HTTP(S).")
        # Reject embedded credentials; content is fetched only by explicit user URL or public results.
        parsed=urllib.parse.urlparse(url)
        if not parsed.hostname or parsed.username or parsed.password:raise ValueError("Nieprawidłowy adres.")
        with self._s().get(url,timeout=(8,15),stream=True) as resp:
            resp.raise_for_status()
            content=b""
            for chunk in resp.iter_content(16384):
                content+=chunk
                if len(content)>900000:break
            soup=BeautifulSoup(content,"html.parser")
            for tag in soup(["script","style","nav","footer","header","noscript","form","aside"]):tag.decompose()
            title=soup.title.get_text(" ",strip=True) if soup.title else parsed.hostname
            ps=[p.get_text(" ",strip=True) for p in soup.find_all(["p","li","h2","h3"]) if len(p.get_text(" ",strip=True))>35]
            body="\n".join(ps) if ps else soup.get_text("\n",strip=True)
            return title,body[:22000]
    def web(self,q):
        from bs4 import BeautifulSoup
        r=self._s().get("https://html.duckduckgo.com/html/",params={"q":q,"kl":"pl-pl"},timeout=(8,18));r.raise_for_status()
        soup=BeautifulSoup(r.text,"html.parser");results=[]
        for item in soup.select(".result"):
            a=item.select_one(".result__a");snip=item.select_one(".result__snippet")
            if not a:continue
            url=a.get("href","");url=urllib.parse.urljoin("https://duckduckgo.com",url)
            params=urllib.parse.parse_qs(urllib.parse.urlparse(url).query)
            if "uddg" in params:url=params["uddg"][0]
            if not url.startswith(("https://","http://")) or "duckduckgo.com/y.js" in url:continue
            results.append((a.get_text(" ",strip=True),url,snip.get_text(" ",strip=True) if snip else ""))
            if len(results)>=5:break
        return results
    def weather(self,city):
        geo=self._json("https://geocoding-api.open-meteo.com/v1/search",{"name":city,"count":1,"language":"pl","format":"json"}).get("results") or []
        if not geo:return Reply("Nie znalazłem miejscowości "+city+".")
        p=geo[0];data=self._json("https://api.open-meteo.com/v1/forecast",{"latitude":p["latitude"],"longitude":p["longitude"],"current":"temperature_2m,apparent_temperature,relative_humidity_2m,wind_speed_10m,weather_code","timezone":"auto","daily":"temperature_2m_max,temperature_2m_min,precipitation_probability_max","forecast_days":2})
        c=data["current"];daily=data.get("daily",{});out=f"{p['name']}: {c.get('temperature_2m')}°C, odczuwalna {c.get('apparent_temperature')}°C. Wilgotność {c.get('relative_humidity_2m')}%, wiatr {c.get('wind_speed_10m')} km/h."
        if daily.get("temperature_2m_max"):out+=f" Dziś maks. {daily['temperature_2m_max'][0]}°C, min. {daily['temperature_2m_min'][0]}°C. Szansa opadów: {daily['precipitation_probability_max'][0]}%."
        return Reply(out,[("Open-Meteo","https://open-meteo.com/")],json.dumps(daily,ensure_ascii=False))
    def news(self,q):
        query=clean_query(q)
        url="https://news.google.com/rss/search?"+urllib.parse.urlencode({"q":query,"hl":"pl","gl":"PL","ceid":"PL:pl"})
        r=self._s().get(url,timeout=(8,16));r.raise_for_status();root=ET.fromstring(r.content);items=root.findall(".//item")[:8];sources=[];out=[]
        for i,item in enumerate(items,1):
            title=item.findtext("title","");link=item.findtext("link","")
            if title and link:out.append(f"{i}. {title}");sources.append((title,link))
        return Reply("\n".join(out) if out else "Brak wyników.",sources)
    def daily_fact(self,online):
        today=str(dt.date.today())
        try:
            cache=json.loads(self.daily_path.read_text(encoding="utf-8"))
            if cache.get("date")==today or not online:return Reply(("" if cache.get("date")==today else "Ostatnia zapisana ciekawostka: ")+cache["text"],[tuple(x) for x in cache["sources"]])
        except (OSError,ValueError,KeyError):pass
        if not online:return Reply("Włącz Internet, aby pobrać ciekawostkę dnia.")
        data=self._json("https://pl.wikipedia.org/w/api.php",{"action":"query","generator":"random","grnnamespace":0,"grnlimit":5,"prop":"extracts|info","exintro":1,"explaintext":1,"exchars":1000,"inprop":"url","format":"json","formatversion":2})
        for item in data.get("query",{}).get("pages",[]):
            body=item.get("extract","").strip()
            if len(body)>80:
                text=item.get("title","")+": "+body[:700];src=[(item.get("title","Wikipedia"),item.get("fullurl","https://pl.wikipedia.org"))];atomic_json(self.daily_path,{"date":today,"text":text,"sources":src});return Reply(text,src)
        return Reply("Nie udało się pobrać ciekawostki dnia.")
    def respond(self,q,settings,history,last):
        q=q.strip();n=normalize(q);online=settings.get("online",True)
        from wake import more_command
        if more_command(q):
            if last and last.detail:return Reply(last.detail,last.sources)
            return Reply("Nie mam dodatkowych zapisanych informacji. Zapytaj o konkretny szczegół.")
        local=self._local(q,settings)
        if local:return local
        if "ciekawostka dnia" in n:return self.daily_fact(online)
        if not online:
            for m in reversed(history):
                if m.get("role")=="assistant" and keywords(q) and sum(k in normalize(m.get("query","")) for k in keywords(q))>=max(1,len(keywords(q))//2):return Reply("Zapisana odpowiedź (może być nieaktualna):\n"+m["text"],[tuple(x) for x in m.get("sources",[])],m.get("detail",""))
            return Reply("Tryb offline: nie znalazłem pasującej odpowiedzi w historii.")
        try:
            if "pogod" in n:
                city=settings.get("city","Łódź");m=re.search(r"(?i)\b(?:dla|w|we)\s+(.+?)[?!.]?$",q)
                if m:
                    city=m[1].strip()
                    if normalize(city) in ("lodzi","lodz"):city="Łódź"
                    if normalize(city) in ("warszawie","warszawa"):city="Warszawa"
                return self.weather(city)
            if "wiadomosci" in n or n in ("newsy","aktualnosci"):return self.news(q)
            if ("atrakcj" in n or "warto zobaczyc" in n or "co zobaczyc" in n) and ("lodzi" in n or "lodz" in n):
                return Reply("• Ulica Piotrkowska\n• Manufaktura i Muzeum Fabryki\n• Księży Młyn\n• Orientarium Zoo Łódź\n• Centrum Nauki i Techniki EC1\n• Muzeum Kinematografii\n• Park Źródliska i Palmiarnia",[("Wikivoyage · Łódź","https://pl.wikivoyage.org/wiki/Łódź")],"Sprawdź aktualne godziny i bilety na oficjalnych stronach atrakcji.")
            url_match=re.search(r"https?://[^\s]+",q)
            url=url_match[0] if url_match else settings.get("pinned","")
            if url:
                title,body=self.page(url,q)
                if not body.strip():return Reply("Nie udało się odczytać treści strony.")
                return Reply(paragraphs(body,q,5) or body[:1800],[(title,url)],paragraphs(body,q,12) or body[:4000])
            query=clean_query(q)
            # Search the topic rather than long fact question first.
            fact=re.match(r"(?i)^(?:ile ludności ma|ile mieszkańców ma|jaka jest powierzchnia|powierzchnia|liczba ludności|liczba mieszkańców)\s+(.+)$",query)
            topic=fact[1] if fact else query
            try:pages=self.wiki(topic,"pl")
            except Exception:pages=[]
            topic_terms=keywords(topic)
            good=[p for p in pages if len(p.get("extract","").strip())>70 and (not topic_terms or any(t[:max(3,len(t)-2)] in normalize(p.get("title","")+" "+p.get("extract","")[:500]) for t in topic_terms))]
            if good:
                p=good[0];exact=self.wikidata_fact(p,q)
                if exact:return exact
                source=(p["title"],p.get("fullurl","https://pl.wikipedia.org/wiki/"+urllib.parse.quote(p["title"])))
                body=p.get("extract","")
                intro=paragraphs(body,q,3) or body[:1200]
                return Reply(intro,[source],paragraphs(body,q,11) or body[:4500])
            if settings.get("english",True):
                try:
                    en=translate(topic,"pl","en",self._s());found=self.wiki(en,"en")
                    if found and found[0].get("extract"):
                        p=found[0];body=p["extract"];intro=paragraphs(body,en,3) or body[:1000]
                        result=translate(intro,"en","pl",self._s())
                        detail=translate(paragraphs(body,en,9)[:3000],"en","pl",self._s()) if len(body)>len(intro) else ""
                        return Reply(result,[(p["title"]+" (Wikipedia EN) ",p.get("fullurl","https://en.wikipedia.org"))],detail)
                except Exception:pass
            results=self.web(query)
            if results:
                title,url,snippet=results[0]
                try:
                    title,body=self.page(url,q);short=paragraphs(body,q,4) or snippet;detail=paragraphs(body,q,12)
                except Exception:short=snippet;detail=""
                if not short:short="Znalazłem pasujące źródła, ale nie udało się odczytać ich treści."
                return Reply(short,[(a,b) for a,b,_ in results],detail or "\n".join(a+": "+c for a,b,c in results if c))
            return Reply("Nie znalazłem pasującej odpowiedzi w dostępnych źródłach.")
        except Exception as e:return Reply("Nie udało się pobrać informacji. Spróbuj ponownie lub podaj adres strony. ("+str(e)[:100]+")")

import os,sys,json,unittest,tempfile,struct
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from wake import WakeRules,question_wait,more_command
from assistant import Assistant,calculate,Reply
from common import Segmenter,Settings,normalize
class Core(unittest.TestCase):
    def test_acoustic(self):
        rows=json.loads((Path(__file__).parent/"wake23-synthetic-results.json").read_text(encoding="utf-8"))
        self.assertEqual(len(rows),23)
        for r in rows:
            with self.subTest(sample=r["phrase"]):
                rules=WakeRules(r["name"]);found,tail=rules.parse(r["general"]["text"])
                actual=(found and not tail) or rules.focused(r["general"],r["focused"],r["span"]/1000,r["soundFrames"])
                self.assertEqual(actual,r["expected"])
    def test_names(self):
        self.assertEqual(WakeRules("Busia").parse("Hej Busiu, jaka pogoda?"),(True,"jaka pogoda?"))
        self.assertFalse(WakeRules("Busia").parse("Kasia pogoda")[0])
        self.assertEqual(WakeRules("Żabka","żabko").parse("Hej Żabko powiedz godzinę"),(True,"powiedz godzinę"))
        self.assertEqual(question_wait(200),120);self.assertEqual(question_wait(1),5);self.assertEqual(question_wait(45),45)
        self.assertTrue(more_command("Więcej informacji"))
    def test_math(self):
        self.assertEqual(calculate("2+3*4"),14);self.assertEqual(calculate("20% z 150"),30);self.assertEqual(calculate("2 razy 4"),8)
        with self.assertRaises((ValueError,SyntaxError)):calculate("__import__('os')")
        with self.assertRaises(ValueError):calculate("2^999")
    def test_local(self):
        with tempfile.TemporaryDirectory() as d:
            a=Assistant(Path(d));settings={"online":False,"name":"Busia"}
            self.assertIn("Busia",a.respond("Jak masz na imię",settings,[],None).text)
            self.assertIn(a.respond("Rzuć monetą",settings,[],None).text,["Orzeł!","Reszka!"])
            self.assertIn("14",a.respond("2+3*4",settings,[],None).text)
            a.respond("Zanotuj kupić mleko",settings,[],None)
            self.assertIn("mleko",a.respond("notatki",settings,[],None).text)
            self.assertEqual(a.respond("więcej",settings,[],Reply("krótko",[],"dłużej")).text,"dłużej")
            self.assertIn("Tryb offline",a.respond("historia świata",settings,[],None).text)
    def test_audio(self):
        seg=Segmenter(6,95,.5,7);now=100
        for _ in range(3):self.assertIsNone(seg.feed(b"\0"*3200,now)[0]);now+=.1
        raw=struct.pack("<h",100)*1600
        for _ in range(6):seg.feed(raw,now);now+=.1
        result=None
        for _ in range(6):
            r,_=seg.feed(b"\0"*3200,now);now+=.1
            if r:result=r
        self.assertIsNotNone(result);self.assertGreater(result[3],1)
if __name__=="__main__":unittest.main()

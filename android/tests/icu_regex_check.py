"""Regression check using host ICU regex, also used by Android. Not an Android device test."""
import ctypes as C
import ctypes.util
import json
import pathlib
import re
import sys
libpath=ctypes.util.find_library("icui18n")
if not libpath:
    raise SystemExit("Install system ICU (libicui18n) to run compatibility check.")
lib=C.CDLL(libpath)
suffix=re.search(r"\.so\.(\d+)",libpath)
def sym(n): return getattr(lib,n+"_"+suffix.group(1) if suffix else n)
openr=sym("uregex_open")
openr.argtypes=[C.POINTER(C.c_uint16),C.c_int32,C.c_uint32,C.c_void_p,C.POINTER(C.c_int32)]
openr.restype=C.c_void_p
close=sym("uregex_close");close.argtypes=[C.c_void_p]
settext=sym("uregex_setText");settext.argtypes=[C.c_void_p,C.POINTER(C.c_uint16),C.c_int32,C.POINTER(C.c_int32)]
find=sym("uregex_find");find.argtypes=[C.c_void_p,C.c_int32,C.POINTER(C.c_int32)];find.restype=C.c_int8
def uc(text):
    b=text.encode("utf-16-le");return (C.c_uint16*(len(b)//2)).from_buffer_copy(b)
def compile_pattern(pattern):
    p=uc(pattern);status=C.c_int32(0);r=openr(p,len(p),0,None,C.byref(status))
    return r,status.value
checks=0
# Reproduce reported Android ICU error; this expression succeeds on a desktop JVM.
old=r"(?isuU).*(?:[+*/^%×÷−]|[0-9]\s*-\s*[0-9]|\b(?:plus|minus|razy|podzielić|podzielic|dzielone|procent|oblicz|policz)\b).*"
r,status=compile_pattern(old)
assert not r and status>0, "Original bad pattern should fail ICU"
checks+=1
# Compile all actual dynamically assembled calculator patterns and static inline patterns.
paths=pathlib.Path(sys.argv[1])
patterns=set(pathlib.Path(sys.argv[2]).read_text().splitlines())
for java in paths.glob("*.java"):
    for literal in re.findall(r'"(?:\\.|[^"\\])*"',java.read_text()):
        try: val=json.loads(literal)
        except Exception: continue
        if val.startswith(("(?i","(?s","(?u","(?m","(?x","(?d","(?U")):
            patterns.add(val)
for pattern in sorted(patterns):
    r,status=compile_pattern(pattern)
    if not r or status>0: raise AssertionError(f"ICU error {status}: {pattern}")
    close(r);checks+=1
# Verify accents and ordinary questions with the actual candidate regex.
candidate=next(p for p in patterns if p.startswith("[+*/^%"))
for q,expected in [("pięć razy sześć",True),("dwadzieścia plus dwa",True),("Pogoda jutro w Łodzi?",False),("Jak powstała Łódź?",False)]:
    r,status=compile_pattern(candidate);text=uc(q);err=C.c_int32(0);settext(r,text,len(text),C.byref(err));found=bool(find(r,0,C.byref(err)));close(r)
    assert err.value<=0 and found==expected,(q,found);checks+=1
print(f"OK: {checks} ICU compatibility checks; original invalid flag reproduced.")

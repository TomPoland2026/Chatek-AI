package pl.chatek.ai;
import org.json.*;import java.nio.file.*;
public class Inline25{
 public static void main(String[] args)throws Exception{
  JSONArray arr=new JSONArray(Files.readString(Path.of(args[0])));int hit=0,base=0,pos=0,neg=0,rejected=0;
  for(int i=0;i<arr.length();i++){
    JSONObject a=arr.getJSONObject(i),g=a.getJSONObject("general");String n=a.getString("name"),trans=g.optString("text");WakeDetector d=new WakeDetector(n,"");
    boolean expected=a.getBoolean("expected"),baseline=WakePhrase.parse(trans,n).found;WakePhrase.Match m=d.speechMatch(trans);
    if(!m.found)m=d.recoverInline(trans,WakeDetector.prefixConfidence(g.toString(),trans),a.getJSONObject("focused").toString());
    if(expected){pos++;if(m.found)hit++;if(baseline)base++;}else{neg++;if(!m.found)rejected++;}
    System.out.println((expected==m.found?"OK":"MISS")+" "+a.getString("phrase")+" -> "+(m.found?m.question.isEmpty()?"PROMPT":m.question:"no wake"));
  }
  System.out.println("Inline: baseline "+base+"/"+pos+", improved "+hit+"/"+pos+", negative "+rejected+"/"+neg);
  if(hit<10||rejected!=neg)throw new AssertionError("inline acoustic regression");
 }
}

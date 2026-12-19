package pl.chatek.ai;
import java.nio.file.*;
import org.json.*;
public class WakeAcousticTest {
    public static void main(String[] args)throws Exception{
        JSONArray fixture=new JSONArray(Files.readString(Path.of(args[0])));int matches=0,positive=0,negative=0,detected=0,rejected=0;
        for(int i=0;i<fixture.length();i++){
            JSONObject row=fixture.getJSONObject(i),general=row.getJSONObject("general"),focused=row.getJSONObject("focused");
            String name=row.getString("name"),transcript=general.optString("text",""),phrase=row.getString("phrase");
            WakeDetector d=new WakeDetector(name,"");
            boolean expected=row.getBoolean("expected"),decision=d.isStandalone(transcript)||d.acceptFocused(transcript,WakeDetector.ordinaryConfidence(general.toString(),transcript),focused.toString(),row.getLong("span"),row.getInt("soundFrames"));
            if(expected)positive++;else negative++;
            if(expected&&decision)detected++;if(!expected&&!decision)rejected++;
            if(decision==expected)matches++;
            System.out.printf("%s | %s | open=%s | focused=%s | %s%n",name,phrase,transcript,focused.optString("text"),decision==expected?"OK":"MISS");
        }
        System.out.printf("%d/%d synthetic examples; wake calls: %d/%d; distractors rejected: %d/%d%n",matches,fixture.length(),detected,positive,rejected,negative);
    }
}

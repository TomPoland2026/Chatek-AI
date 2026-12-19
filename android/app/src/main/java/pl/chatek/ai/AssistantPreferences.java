package pl.chatek.ai;
import android.content.Context;
import android.content.SharedPreferences;

/** Activity#getPreferences uses getLocalClassName, which differs from applicationId for this APK. */
final class AssistantPreferences {
    static String fileName(String packageName,String activityClass){
        String prefix=packageName+".";
        return activityClass.startsWith(prefix)?activityClass.substring(prefix.length()):activityClass;
    }
    static SharedPreferences get(Context c){return c.getSharedPreferences(fileName(c.getPackageName(),MainActivity.class.getName()),Context.MODE_PRIVATE);}
}

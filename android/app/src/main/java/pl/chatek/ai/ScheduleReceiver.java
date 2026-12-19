package pl.chatek.ai;
import android.content.*;
import android.app.AlarmManager;

public final class ScheduleReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent intent){
        String action=intent==null?null:intent.getAction();
        if(ScheduleManager.FIRE.equals(action)){
            ScheduleManager.Entry e=ScheduleManager.fire(c,intent.getIntExtra("id",-1));if(e==null)return;
            if(!ScheduleManager.alerts(c)||e.kind==ScheduleCommand.Kind.REMINDER&&!AssistantPreferences.get(c).getBoolean("readReminderAtDue",false)){ScheduleManager.notify(c,e,false);return;}
            try{c.startForegroundService(new Intent(c,AlarmRingService.class).setAction(ScheduleManager.RING).putExtra("entry",e.json().toString()));}
            catch(Exception unavailable){ScheduleManager.notify(c,e,false);}
        }else if(Intent.ACTION_BOOT_COMPLETED.equals(action)||Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)||AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED.equals(action)||Intent.ACTION_TIME_CHANGED.equals(action)||Intent.ACTION_TIMEZONE_CHANGED.equals(action)){
            ScheduleManager.reconcile(c,Intent.ACTION_TIMEZONE_CHANGED.equals(action));
        }
    }
}

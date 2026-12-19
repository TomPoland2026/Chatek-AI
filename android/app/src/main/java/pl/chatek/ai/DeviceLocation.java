package pl.chatek.ai;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.*;
import android.os.*;
import java.util.*;
import java.util.concurrent.*;

/** On-demand position only. No background location permission, tracking or periodic upload. */
final class DeviceLocation {
    static boolean permitted(Context c){return c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED||c.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED;}
    static boolean enabled(Context c){LocationManager lm=c.getSystemService(LocationManager.class);if(lm==null)return false;try{return Build.VERSION.SDK_INT>=28?lm.isLocationEnabled():lm.isProviderEnabled(LocationManager.GPS_PROVIDER)||lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER);}catch(Exception e){return false;}}
    static boolean allowed(Context c){return AssistantPreferences.get(c).getBoolean("gpsEnabled",false)&&permitted(c)&&enabled(c);}
    static final class Fix {
        final double lat,lon,accuracy;final boolean approximate;
        Fix(double a,double b,double c,boolean approx){lat=a;lon=b;accuracy=c;approximate=approx;}
        String coords(){return String.format(Locale.US,"%.5f,%.5f",lat,lon);}
    }
    private static boolean fresh(Location l,long maxAge){return l!=null&&l.getElapsedRealtimeNanos()>0&&(SystemClock.elapsedRealtimeNanos()-l.getElapsedRealtimeNanos())/1000000<=maxAge&&Double.isFinite(l.getLatitude())&&Double.isFinite(l.getLongitude());}
    private static Fix fix(Location l,boolean precise){
        // Coarse permission is respected; never promote approximate coordinates to precise.
        double lat=l.getLatitude(),lon=l.getLongitude();if(!precise){lat=Math.round(lat*1000)/1000d;lon=Math.round(lon*1000)/1000d;}
        return new Fix(lat,lon,l.hasAccuracy()?l.getAccuracy():1000,!precise);
    }
    static Fix get(Context c,boolean backgroundLocationReady)throws Exception{
        if(!AssistantPreferences.get(c).getBoolean("gpsEnabled",false)||!permitted(c))throw new IllegalStateException("Zezwól na GPS w Chatek → Lokalizacja GPS.");
        if(!enabled(c))throw new IllegalStateException("Włącz lokalizację w Androidzie.");
        if(!backgroundLocationReady)throw new IllegalStateException("Uruchom ponownie W tle po włączeniu GPS, aby lokalizacja była dostępna przy zablokowanym ekranie.");
        LocationManager lm=c.getSystemService(LocationManager.class);boolean precise=c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED;
        List<String> providers=new ArrayList<>();if(precise&&lm.isProviderEnabled(LocationManager.GPS_PROVIDER))providers.add(LocationManager.GPS_PROVIDER);if(lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER))providers.add(LocationManager.NETWORK_PROVIDER);
        if(providers.isEmpty()){for(String p:lm.getProviders(true))if(!p.equals(LocationManager.PASSIVE_PROVIDER))providers.add(p);}
        Location recent=null;
        for(String p:providers)try{Location l=lm.getLastKnownLocation(p);if(fresh(l,60000)&&(recent==null||l.getAccuracy()<recent.getAccuracy()))recent=l;}catch(Exception ignored){}
        if(recent!=null&&(recent.getAccuracy()<250||!precise))return fix(recent,precise);
        HandlerThread thread=new HandlerThread("Chatek-GPS");thread.start();
        CountDownLatch latch=new CountDownLatch(1);final Location[] result={null};final List<LocationListener> listeners=new ArrayList<>();
        try{
            for(String p:providers){
                LocationListener listener=new LocationListener(){public void onLocationChanged(Location l){if(!fresh(l,60000))return;synchronized(result){if(result[0]==null||l.getAccuracy()<result[0].getAccuracy())result[0]=l;}if(!precise||l.getAccuracy()<250)latch.countDown();}public void onStatusChanged(String p,int s,Bundle b){}public void onProviderEnabled(String p){}public void onProviderDisabled(String p){}};
                try{lm.requestLocationUpdates(p,0,0,listener,thread.getLooper());listeners.add(listener);}catch(SecurityException ex){throw new IllegalStateException("Android nie udostępnił GPS. Sprawdź zgodę i ponownie uruchom nasłuch.");}catch(Exception ignored){}
            }
            if(!listeners.isEmpty())latch.await(12,TimeUnit.SECONDS);
            Location l; synchronized(result){l=result[0];}if(l!=null)return fix(l,precise);if(recent!=null)return fix(recent,precise);
            throw new IllegalStateException("Nie udało się ustalić położenia. Sprawdź GPS i spróbuj na zewnątrz lub wpisz nazwę miejscowości.");
        }finally{for(LocationListener l:listeners)try{lm.removeUpdates(l);}catch(Exception ignored){}thread.quitSafely();}
    }
}

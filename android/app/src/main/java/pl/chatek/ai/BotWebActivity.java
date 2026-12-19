package pl.chatek.ai;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import java.util.*;

public class BotWebActivity extends Activity {
    private static final String HOME="https://torsteinwiking.pl/bot/";
    private WebView web;private PermissionRequest request;private boolean reload;
    private static boolean origin(Uri u){return u!=null&&"https".equals(u.getScheme())&&("torsteinwiking.pl".equals(u.getHost())||"www.torsteinwiking.pl".equals(u.getHost()))&&(u.getPort()==-1||u.getPort()==443);}
    @Override public void onCreate(Bundle b){super.onCreate(b);LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setBackgroundColor(0xff11161f);root.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(0,i.getSystemWindowInsetTop(),0,i.getSystemWindowInsetBottom());return i;});setContentView(root);LinearLayout buttons=new LinearLayout(this);Button back=new Button(this);back.setText("← Chatek");back.setOnClickListener(v->finish());buttons.addView(back);Button browser=new Button(this);browser.setText("Otwórz w przeglądarce");browser.setOnClickListener(v->open(HOME));buttons.addView(browser);root.addView(buttons);TextView note=new TextView(this);note.setText("Bot WWW • kamera/gesty działają w osobnej sesji witryny. Nie sterują natywnym czatem.");note.setTextColor(0xffd0e4ef);note.setPadding(12,6,12,8);root.addView(note);web=new WebView(this);root.addView(web,new LinearLayout.LayoutParams(-1,0,1));WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setMediaPlaybackRequiresUserGesture(true);CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
        web.setWebViewClient(new WebViewClient(){@Override public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){if(!r.isForMainFrame())return false;Uri u=r.getUrl();if(origin(u)&&u.getPath()!=null&&u.getPath().startsWith("/bot"))return false;if("https".equals(u.getScheme()))open(u.toString());return true;}});
        web.setWebChromeClient(new WebChromeClient(){@Override public void onPermissionRequest(PermissionRequest p){runOnUiThread(()->ask(p));}@Override public void onPermissionRequestCanceled(PermissionRequest p){if(request==p)request=null;}});
        web.loadUrl(HOME);
    }
    private void open(String url){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(Exception e){Toast.makeText(this,"Nie można otworzyć przeglądarki",Toast.LENGTH_SHORT).show();}}
    private void ask(PermissionRequest p){if(!origin(p.getOrigin())||request!=null){p.deny();return;}List<String> perms=new ArrayList<>();for(String r:p.getResources()){if(PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(r))perms.add(android.Manifest.permission.CAMERA);else if(PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(r))perms.add(android.Manifest.permission.RECORD_AUDIO);}if(perms.isEmpty()){p.deny();return;}
        new AlertDialog.Builder(this).setTitle("Dostęp dla torsteinwiking.pl").setMessage("Witryna prosi o dostęp do "+(perms.contains(android.Manifest.permission.CAMERA)?"kamery ":"")+(perms.contains(android.Manifest.permission.RECORD_AUDIO)?"mikrofonu":"")+". To osobna sesja internetowa. Zezwól tylko, jeśli chcesz użyć tej funkcji.").setPositiveButton("Zezwól",(d,w)->{request=p;List<String> need=new ArrayList<>();for(String permission:perms)if(checkSelfPermission(permission)!=PackageManager.PERMISSION_GRANTED)need.add(permission);if(need.isEmpty())grant();else requestPermissions(need.toArray(new String[0]),201);}).setNegativeButton("Odmów",(d,w)->p.deny()).setOnCancelListener(d->p.deny()).show();}
    private void grant(){PermissionRequest p=request;request=null;if(p==null)return;List<String> allowed=new ArrayList<>();for(String r:p.getResources()){if(PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(r)&&checkSelfPermission(android.Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)allowed.add(r);if(PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(r)&&checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED)allowed.add(r);}if(allowed.isEmpty())p.deny();else p.grant(allowed.toArray(new String[0]));}
    @Override public void onRequestPermissionsResult(int code,String[] p,int[] g){super.onRequestPermissionsResult(code,p,g);if(code==201)grant();}
    @Override protected void onPause(){super.onPause();if(web!=null)web.onPause();}
    @Override protected void onResume(){super.onResume();if(web!=null){web.onResume();if(reload){reload=false;web.loadUrl(HOME);}}}
    @Override protected void onStop(){super.onStop();if(request!=null){request.deny();request=null;}if(web!=null){web.loadUrl("about:blank");reload=true;}}
    @Override protected void onDestroy(){if(web!=null){web.destroy();web=null;}super.onDestroy();}
}

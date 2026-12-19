package pl.chatek.ai;

import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.*;
import android.os.*;
import android.speech.tts.TextToSpeech;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;

public class MainActivity extends Activity {
    private static final int BG=0xff101521,PANEL=0xff1b2334,FIELD=0xff29364a,USER=0xff214b68,FG=0xfff1f5ff,MUTED=0xffb6c4d9,ACCENT=0xff9ec7ff,LINE=0xff40536b;
    private Store store;private LinearLayout root,chat,composer;private ScrollView scroller;private EditText input;private Button send,onlineButton,offlineButton,stop;private TextView subtitle,progress;private boolean offline=false,busy=false;private ExecutorService work=Executors.newSingleThreadExecutor();private Future<?> pending;private long requestId=0;private boolean destroyed=false,voiceQuestion=false,preparingModel=false;private volatile boolean foreground=false;
    private VoiceCapture voice,wakeTest;private int wakeTestCycle=0;private VoiceSpeaker speaker;private int voiceGeneration=0;private boolean permissionContinuous=false;private Button mic,listen,backgroundListen,clearSite,stopSpeech;private boolean backgroundRequested=false,backgroundPermissionPending=false,backgroundWasActive=false;private long backgroundRevision=-1;private TextView voiceStatus,siteLabel;private CheckBox wake,autoRead;private String pinnedSite="";private final Handler ui=new Handler(Looper.getMainLooper());
    private List<Source> newsItems=new ArrayList<>();private int newsOffset=0,factIndex=0,replyCycle=0;private String lastNewsQuery="wiadomości z Polski";private android.media.MediaPlayer radio;private String radioTitle="";
    private LinearLayout busyRow,voiceOptions;private Button voiceOptionsButton;private boolean schedulePermissionPending=false;private Button micSettingsButton;private volatile boolean testingMic=false;private Runnable afterMicTest;private SpeechSignal.Config pendingMicTest;
    private SharedPreferences prefs(){return getPreferences(MODE_PRIVATE);}
    private static final Pattern SOURCE_COMMAND=Pattern.compile("(?iu)^(?:przeczytaj\\s+)?(?:źródło|zrodlo|strona|wynik)\\s*(\\d+)(?:\\s+(.*))?$");
    @Override public void onCreate(Bundle b){super.onCreate(b);store=Store.shared(this);MicSettings.migrate(prefs());if(!prefs().getBoolean("assistantVoice18",false))prefs().edit().putBoolean("assistantVoice18",true).putBoolean("wake",true).apply();offline=getPreferences(MODE_PRIVATE).getBoolean("offline",false);pinnedSite=getPreferences(MODE_PRIVATE).getString("pinnedSite","");speaker=new VoiceSpeaker(this,message->{if(!destroyed)Toast.makeText(this,message,Toast.LENGTH_LONG).show();});speaker.configure(prefs().getString("ttsVoice",""),prefs().getFloat("ttsRate",1f));setVolumeControlStream(android.media.AudioManager.STREAM_MUSIC);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);build();render(false);ScheduleManager.ensureChannels(this);handleShared(getIntent());if(getIntent().getBooleanExtra(ScheduleManager.SHOW,false))ui.post(this::scheduleDialog);}
    @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);handleShared(i);if(i.getBooleanExtra(ScheduleManager.SHOW,false))ui.post(this::scheduleDialog);}
    private void handleShared(Intent i){if(i!=null&&Intent.ACTION_SEND.equals(i.getAction())){String txt=i.getStringExtra(Intent.EXTRA_TEXT);if(txt!=null){input.setText(WebEngine.limit(txt,4000));input.setSelection(input.length());Toast.makeText(this,"Udostępniony tekst jest gotowy do wysłania.",Toast.LENGTH_LONG).show();}}}
    private int dp(float x){return Math.round(x*getResources().getDisplayMetrics().density);}
    private GradientDrawable shape(int color,int radius){GradientDrawable b=new GradientDrawable();b.setColor(color);b.setCornerRadius(dp(radius));return b;}
    private GradientDrawable outline(int color,int radius){GradientDrawable b=shape(color,radius);b.setStroke(dp(1),LINE);return b;}
    private TextView text(String value,int sp,int color,boolean bold){TextView t=new TextView(this);t.setText(value);t.setTextSize(sp);t.setTextColor(color);if(bold)t.setTypeface(null,Typeface.BOLD);return t;}
    private LinearLayout vert(){LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);return v;}
    private LinearLayout row(){LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.HORIZONTAL);v.setGravity(Gravity.CENTER_VERTICAL);return v;}
    private void gap(LinearLayout p,int h){View a=new View(this);p.addView(a,new LinearLayout.LayoutParams(1,dp(h)));}
    private Button btn(String label,boolean primary,Runnable action){Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setTextSize(14);b.setSingleLine(false);b.setMaxLines(2);b.setTypeface(null,Typeface.BOLD);b.setTextColor(primary?0xff152c3a:FG);b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x24ffffff),shape(primary?ACCENT:FIELD,13),null));b.setMinHeight(dp(44));b.setPadding(dp(10),dp(4),dp(10),dp(4));b.setOnClickListener(v->action.run());return b;}
    private void pair(LinearLayout p,View a,View b){LinearLayout r=row();LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(0,0,dp(8),0);r.addView(a,lp);r.addView(b,new LinearLayout.LayoutParams(0,-2,1));p.addView(r,new LinearLayout.LayoutParams(-1,-2));}
    private void trio(LinearLayout p,View a,View b,View c){LinearLayout r=row();for(View v:new View[]{a,b,c}){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);if(v!=c)lp.setMargins(0,0,dp(6),0);r.addView(v,lp);}p.addView(r,new LinearLayout.LayoutParams(-1,-2));}
    private void build(){
        root=vert();root.setBackgroundColor(BG);setContentView(root);
        root.setOnApplyWindowInsetsListener((v,insets)->{if(Build.VERSION.SDK_INT>=30){android.graphics.Insets a=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());android.graphics.Insets k=insets.getInsets(WindowInsets.Type.ime());v.setPadding(a.left,a.top,a.right,Math.max(a.bottom,k.bottom));}else v.setPadding(0,insets.getSystemWindowInsetTop(),0,insets.getSystemWindowInsetBottom());return insets;});root.requestApplyInsets();
        LinearLayout head=vert();head.setPadding(dp(14),dp(10),dp(14),dp(8));LinearLayout r=row();
        TextView logo=text("C",25,0xff152c3a,true);logo.setGravity(Gravity.CENTER);logo.setBackground(shape(ACCENT,14));LinearLayout.LayoutParams iconLP=new LinearLayout.LayoutParams(dp(46),dp(46));iconLP.setMargins(0,0,dp(12),0);r.addView(logo,iconLP);
        LinearLayout label=vert();label.addView(text("Chatek AI",24,FG,true));subtitle=text("Połączony z internetem",12,MUTED,false);label.addView(subtitle);r.addView(label,new LinearLayout.LayoutParams(0,-2,1));
        Button menu=btn("Menu",false,this::menu);menu.setContentDescription("Menu i opcje rozmowy");r.addView(menu,new LinearLayout.LayoutParams(dp(68),-2));head.addView(r);
        gap(head,10);onlineButton=btn("Internet",true,()->setMode(false));offlineButton=btn("Offline",false,()->setMode(true));pair(head,onlineButton,offlineButton);
        gap(head,6);trio(head,btn("Narzędzia",false,this::toolsDialog),btn("Historia",false,()->historyDialog("")),btn("Ustawienia",false,this::settingsDialog));
        gap(head,7);LinearLayout sr=row();siteLabel=text("",12,MUTED,false);siteLabel.setMaxLines(2);sr.addView(siteLabel,new LinearLayout.LayoutParams(0,-2,1));Button site=btn("Wybierz stronę",false,this::siteDialog);sr.addView(site,new LinearLayout.LayoutParams(dp(126),-2));clearSite=btn("×",false,()->pin(""));clearSite.setContentDescription("Usuń przypiętą stronę");sr.addView(clearSite,new LinearLayout.LayoutParams(dp(48),-2));head.addView(sr);refreshSite();root.addView(head,new LinearLayout.LayoutParams(-1,-2));
        scroller=new ScrollView(this);scroller.setFillViewport(true);scroller.setClipToPadding(false);chat=vert();chat.setPadding(dp(14),dp(8),dp(14),dp(12));scroller.addView(chat,new ScrollView.LayoutParams(-1,-2));root.addView(scroller,new LinearLayout.LayoutParams(-1,0,1));
        composer=vert();composer.setPadding(dp(12),dp(8),dp(12),dp(10));composer.setBackground(shape(PANEL,18));
        busyRow=row();progress=text("",12,MUTED,false);busyRow.addView(progress,new LinearLayout.LayoutParams(0,-2,1));stop=btn("Anuluj",false,this::cancel);stop.setVisibility(View.GONE);busyRow.addView(stop,new LinearLayout.LayoutParams(dp(84),-2));busyRow.setVisibility(View.GONE);composer.addView(busyRow);
        LinearLayout vs=row();voiceStatus=text("Mikrofon wyłączony",12,MUTED,false);voiceStatus.setMaxLines(2);vs.addView(voiceStatus,new LinearLayout.LayoutParams(0,-2,1));
        voiceOptionsButton=btn("Opcje głosu ▾",false,()->{boolean show=voiceOptions.getVisibility()!=View.VISIBLE;voiceOptions.setVisibility(show?View.VISIBLE:View.GONE);voiceOptionsButton.setText(show?"Opcje głosu ▴":"Opcje głosu ▾");});vs.addView(voiceOptionsButton,new LinearLayout.LayoutParams(dp(130),-2));composer.addView(vs);gap(composer,5);
        mic=btn("Pytanie",false,()->toggleVoice(false));listen=btn("Asystent",true,()->toggleVoice(true));backgroundListen=btn("W tle",false,this::toggleBackground);trio(composer,mic,listen,backgroundListen);
        voiceOptions=vert();gap(voiceOptions,5);
        LinearLayout voiceOpts=row();wake=new CheckBox(this);wake.setText("Hasło "+prefs().getString("wakeName","Chatek"));wake.setTextSize(13);wake.setTextColor(FG);wake.setChecked(prefs().getBoolean("wake",true));wake.setOnCheckedChangeListener((b,v)->{prefs().edit().putBoolean("wake",v).apply();if(voice!=null&&voice.running()){boolean repeat=voice.continuous();stopVoice();ui.postDelayed(()->{if(foreground&&!busy)prepareVoice(repeat);},450);}});voiceOpts.addView(wake,new LinearLayout.LayoutParams(0,-2,1));
        autoRead=new CheckBox(this);autoRead.setText("Czytaj odpowiedzi");autoRead.setTextSize(13);autoRead.setTextColor(FG);autoRead.setChecked(prefs().getBoolean("autoRead",true));autoRead.setOnCheckedChangeListener((b,v)->prefs().edit().putBoolean("autoRead",v).apply());voiceOpts.addView(autoRead,new LinearLayout.LayoutParams(0,-2,1));voiceOptions.addView(voiceOpts);
        micSettingsButton=btn(micLabel(),false,this::quickMicDialog);stopSpeech=btn("Zatrzymaj lektora",false,()->{if(BackgroundAssistantService.active()){BackgroundAssistantService.stopSpeakingFromUi();return;}replyCycle++;speaker.stop();stopRadio();resumeVoice();});pair(voiceOptions,micSettingsButton,stopSpeech);composer.addView(voiceOptions);voiceOptions.setVisibility(View.GONE);
        gap(composer,8);
        LinearLayout inputRow=row();input=new EditText(this);input.setTextColor(FG);input.setHintTextColor(MUTED);input.setHint("Napisz pytanie…");input.setTextSize(16);input.setMinLines(1);input.setMaxLines(3);input.setPadding(dp(14),dp(12),dp(12),dp(12));input.setBackground(outline(BG,16));input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE|android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);input.setImeOptions(EditorInfo.IME_ACTION_SEND);LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(0,-2,1);ip.setMargins(0,0,dp(8),0);inputRow.addView(input,ip);send=btn("Wyślij",true,()->submit(input.getText().toString()));send.setContentDescription("Wyślij pytanie");inputRow.addView(send,new LinearLayout.LayoutParams(dp(78),dp(50)));composer.addView(inputRow);root.addView(composer,new LinearLayout.LayoutParams(-1,-2));
        input.setOnEditorActionListener((v,id,event)->{if(id==EditorInfo.IME_ACTION_SEND){submit(input.getText().toString());return true;}return false;});updateMode();
    }
    private void setMode(boolean value){if(busy){Toast.makeText(this,"Najpierw zakończ albo anuluj wyszukiwanie.",Toast.LENGTH_SHORT).show();return;}offline=value;getPreferences(MODE_PRIVATE).edit().putBoolean("offline",offline).apply();updateMode();}
    private void updateMode(){onlineButton.setBackground(shape(offline?FIELD:ACCENT,12));onlineButton.setTextColor(offline?FG:0xff152c3a);offlineButton.setBackground(shape(offline?ACCENT:FIELD,12));offlineButton.setTextColor(offline?0xff152c3a:FG);subtitle.setText(offline?"Offline · lokalne informacje":"Internet · odpowiedzi ze źródeł");input.setHint(offline?"Przeszukaj zapisane informacje…":"Zapytaj lub wklej adres strony…");}
    private void setBusy(boolean b,String description){busy=b;send.setEnabled(!b);send.setAlpha(b?.55f:1f);stop.setVisibility(b?View.VISIBLE:View.GONE);progress.setText(description);busyRow.setVisibility(b||(description!=null&&!description.isEmpty())?View.VISIBLE:View.GONE);onlineButton.setEnabled(!b);offlineButton.setEnabled(!b);if(b){if(voice!=null&&voice.running()){voice.pause();voiceStatus.setText("Nasłuch wstrzymany — szukam odpowiedzi.");}scrollBottom();}}
    private void scrollBottom(){scroller.post(()->scroller.fullScroll(View.FOCUS_DOWN));}
    private void render(boolean bottom){chat.removeAllViews();if(store.messages.isEmpty())welcome();int start=Math.max(0,store.messages.size()-22);if(start>0){TextView t=text("Ostatnie 22 wiadomości • pełne archiwum w Historii rozmów.",11,MUTED,false);t.setGravity(Gravity.CENTER);chat.addView(t);gap(chat,8);}for(int i=start;i<store.messages.size();i++)renderMessage(store.messages.get(i));if(bottom)scrollBottom();}
    private void welcome(){
        gap(chat,12);LinearLayout hero=vert();hero.setBackground(outline(PANEL,20));hero.setPadding(dp(17),dp(18),dp(17),dp(18));
        hero.addView(text("Cześć! W czym mogę pomóc?",23,FG,true));gap(hero,8);hero.addView(text("Napisz pytanie lub włącz asystenta głosowego.",15,MUTED,false));gap(hero,14);
        hero.addView(btn("Włącz asystenta",true,()->toggleVoice(true)),new LinearLayout.LayoutParams(-1,-2));chat.addView(hero);gap(chat,14);
        chat.addView(text("Na początek",16,FG,true));gap(chat,7);
        pair(chat,btn("Pogoda",false,()->submit("Pogoda")),btn("Wiadomości",false,()->submit("Wiadomości z Polski")));gap(chat,6);
        pair(chat,btn("Budzik i minutnik",false,this::scheduleDialog),btn("Miejsca w pobliżu",false,this::gpsDialog));gap(chat,6);
        pair(chat,btn("Kalkulator",false,this::calculator),btn("Wszystkie narzędzia",false,this::toolsDialog));gap(chat,10);
    }
    private void renderMessage(Store.Message msg){LinearLayout outer=vert();outer.setGravity(msg.user?Gravity.END:Gravity.START);LinearLayout bubble=vert();bubble.setPadding(dp(13),dp(11),dp(13),dp(11));bubble.setBackground(shape(msg.user?USER:PANEL,17));LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(msg.user?-2:-1,-2);params.setMargins(msg.user?dp(30):0,0,msg.user?0:dp(8),0);outer.addView(bubble,params);if(!msg.user){TextView brand=text("CHATEK",10,ACCENT,true);bubble.addView(brand);gap(bubble,5);}TextView body=text(msg.text,16,FG,false);body.setLineSpacing(dp(2),1.10f);body.setTextIsSelectable(true);bubble.addView(body);if(!msg.sources.isEmpty()&&!msg.user){
            gap(bubble,8);LinearLayout controls=row();LinearLayout cards=vert();cards.setVisibility(View.GONE);
            Button more=btn("Więcej",true,()->expandAnswer(msg,"",-1));
            Button reveal=btn("Źródła ("+msg.sources.size()+") ▾",false,()->{boolean show=cards.getVisibility()!=View.VISIBLE;cards.setVisibility(show?View.VISIBLE:View.GONE);});
            controls.addView(more,new LinearLayout.LayoutParams(0,dp(40),1));LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(0,dp(40),1);rp.setMargins(dp(6),0,0,0);controls.addView(reveal,rp);bubble.addView(controls);
            int i=0;for(Source src:msg.sources){gap(cards,8);sourceCard(cards,src,++i,msg.query);}bubble.addView(cards);
        }
        if(!msg.user){gap(bubble,6);LinearLayout actions=row();Button copy=btn("Kopiuj",false,()->copy(msg.text));actions.addView(copy,new LinearLayout.LayoutParams(0,dp(36),1));View space=new View(this);actions.addView(space,new LinearLayout.LayoutParams(dp(7),1));Button speech=btn("Odczytaj",false,()->readAloud(msg.text));actions.addView(speech,new LinearLayout.LayoutParams(0,dp(36),1));if(!msg.query.trim().isEmpty()){View gs=new View(this);actions.addView(gs,new LinearLayout.LayoutParams(dp(7),1));Button web=btn("WWW",false,()->openSearch(msg.query));actions.addView(web,new LinearLayout.LayoutParams(0,dp(36),1));}bubble.addView(actions);}
        chat.addView(outer,new LinearLayout.LayoutParams(-1,-2));gap(chat,12);}
    private String domain(String url){try{return new java.net.URI(url).getHost();}catch(Exception e){return url;}}
    private void sourceCard(LinearLayout parent,Source source,int number,String question){LinearLayout c=vert();c.setPadding(dp(11),dp(10),dp(11),dp(10));c.setBackground(outline(FIELD,13));TextView tag=text(number+"  •  "+source.provider,11,ACCENT,true);c.addView(tag);gap(c,4);TextView title=text(source.title,15,FG,true);c.addView(title);TextView link=text(domain(source.url)==null?source.url:domain(source.url),11,MUTED,false);c.addView(link);if(!source.snippet.trim().isEmpty()){gap(c,5);TextView sn=text(WebEngine.limit(source.snippet,650),13,MUTED,false);sn.setTextIsSelectable(true);c.addView(sn);}gap(c,8);LinearLayout links=row();Button read=btn("Pytaj",true,()->readSource(source,question));Button open=btn("Otwórz",false,()->openBrowser(source.url));Button save=btn(store.isSaved(source.url)?"✓ Zapisane":"Zapisz",false,()->{if(store.isSaved(source.url)){store.unbookmark(source.url);Toast.makeText(this,"Usunięto z zapisanych",Toast.LENGTH_SHORT).show();}else{store.bookmark(source);Toast.makeText(this,"Zapisano lokalnie",Toast.LENGTH_SHORT).show();}render(false);});for(Button b:new Button[]{read,open,save}){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(40),1);if(b!=save)lp.setMargins(0,0,dp(6),0);links.addView(b,lp);}c.addView(links);parent.addView(c,new LinearLayout.LayoutParams(-1,-2));}
    private void copy(String value){android.content.ClipboardManager c=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);c.setPrimaryClip(ClipData.newPlainText("Chatek AI",value));Toast.makeText(this,"Skopiowano tekst",Toast.LENGTH_SHORT).show();}
    private void readAloud(String value){readAloud(value,false);}
    private void readAloud(String value,boolean continuation){if(!foreground)return;stopBackgroundForUi();stopRadio();int cycle=++replyCycle;if(voice!=null&&voice.running()){if(voice.continuous()&&prefs().getBoolean("barge",false)){voice.interruptOnly(true);voice.resume();}else voice.pause();}voiceStatus.setText("Czytam odpowiedź…");speaker.speak(value,()->ui.postDelayed(()->{if(cycle==replyCycle)resumeVoice(continuation);},300));}
    private void pin(String url){pinnedSite=url;getPreferences(MODE_PRIVATE).edit().putString("pinnedSite",url).apply();refreshSite();}
    private void refreshSite(){if(siteLabel==null)return;siteLabel.setText(pinnedSite.isEmpty()?"Cały internet":"Strona: "+domain(pinnedSite));clearSite.setVisibility(pinnedSite.isEmpty()?View.GONE:View.VISIBLE);}
    private void siteDialog(){if(busy)return;EditText field=new EditText(this);field.setSingleLine(true);field.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);field.setHint("https://przyklad.pl");field.setText(pinnedSite);new AlertDialog.Builder(this).setTitle("Strona do pytań").setMessage("Kolejne pytania będą dotyczyły tej witryny. Chatek odczyta stronę i do trzech pasujących podstron.").setView(field).setPositiveButton("Ustaw",(d,w)->{String u=WebEngine.findUrl(field.getText().toString().trim());if(u==null||WebEngine.hostKey(u).isEmpty())Toast.makeText(this,"Podaj poprawny adres strony.",Toast.LENGTH_LONG).show();else{pin(u);Toast.makeText(this,"Teraz zadaj pytanie o tę stronę.",Toast.LENGTH_SHORT).show();}}).setNegativeButton("Anuluj",null).show();}
    private void toggleVoice(boolean continuous){if(testingMic)return;stopBackgroundForUi();if(voice!=null&&voice.running()){stopVoice();return;}if(busy||preparingModel)return;permissionContinuous=continuous;if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=android.content.pm.PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},101);return;}prepareVoice(continuous);}
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] grants){super.onRequestPermissionsResult(code,permissions,grants);
        if(code==104){boolean allowed=DeviceLocation.permitted(this);prefs().edit().putBoolean("gpsEnabled",allowed).apply();if(allowed&&BackgroundAssistantService.active()){stopBackgroundForUi();Toast.makeText(this,"GPS włączony. Ponownie uruchom W tle, aby korzystać z GPS przy blokadzie ekranu.",Toast.LENGTH_LONG).show();}else Toast.makeText(this,allowed?"Lokalizacja dostępna na żądanie.":"Nie przyznano dostępu do lokalizacji.",Toast.LENGTH_LONG).show();return;}
        if(code==105){if(ScheduleManager.alerts(this))Toast.makeText(this,"Powiadomienia dostępne. Ustaw termin.",Toast.LENGTH_LONG).show();return;}
        if(code==103){backgroundPermissionPending=false;boolean granted=grants.length>0;for(int g:grants)granted&=g==android.content.pm.PackageManager.PERMISSION_GRANTED;if(!granted){backgroundRequested=false;Toast.makeText(this,"Tryb tła wymaga zgody na mikrofon i widoczne powiadomienia.",Toast.LENGTH_LONG).show();refreshBackgroundUi();}else ui.postDelayed(()->{if(!destroyed)continueBackgroundStart();},200);return;}if(code==102){if(grants.length>0&&grants[0]==android.content.pm.PackageManager.PERMISSION_GRANTED)ui.post(()->micTest(pendingMicTest==null?MicSettings.read(prefs()):pendingMicTest));else Toast.makeText(this,"Brak zgody na mikrofon",Toast.LENGTH_SHORT).show();return;}if(code==101){if(grants.length>0&&grants[0]==android.content.pm.PackageManager.PERMISSION_GRANTED)ui.post(()->{if(!destroyed)prepareVoice(permissionContinuous);});else voiceStatus.setText("Brak dostępu do mikrofonu.");}}
    private void toggleBackground(){
        if(testingMic)return;
        if(BackgroundAssistantService.active()){BackgroundAssistantService.stopFromActivity(this);refreshBackgroundUi();return;}
        if(busy||preparingModel){Toast.makeText(this,"Najpierw zakończ trwającą operację.",Toast.LENGTH_SHORT).show();return;}
        backgroundRequested=true;continueBackgroundStart();
    }
    private void continueBackgroundStart(){
        if(!backgroundRequested||destroyed||!foreground||backgroundPermissionPending||preparingModel||busy||testingMic)return;
        if(BackgroundAssistantService.active()){backgroundRequested=false;refreshBackgroundUi();return;}
        List<String> missing=new ArrayList<>();
        if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=android.content.pm.PackageManager.PERMISSION_GRANTED)missing.add(android.Manifest.permission.RECORD_AUDIO);
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)missing.add(android.Manifest.permission.POST_NOTIFICATIONS);
        if(!missing.isEmpty()){backgroundPermissionPending=true;requestPermissions(missing.toArray(new String[0]),103);return;}
        BackgroundAssistantService.ensureChannel(this);
        if(!BackgroundAssistantService.notificationsAllowed(this)){
            backgroundRequested=false;
            new AlertDialog.Builder(this).setTitle("Powiadomienia asystenta").setMessage("Tryb tła wymaga widocznego powiadomienia z przyciskiem Zatrzymaj. Włącz powiadomienia aplikacji, a następnie ponownie naciśnij W tle.").setPositiveButton("Ustawienia powiadomień",(d,w)->{
                try{startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName()));}catch(Exception ignored){}
            }).setNegativeButton("Anuluj",null).show();return;
        }
        if(!PolishModel.ready(this)){
            if(offline||!connected()){backgroundRequested=false;voiceStatus.setText("Włącz Internet, aby pobrać polski model mowy.");return;}
            new AlertDialog.Builder(this).setTitle("Polski model rozpoznawania mowy").setMessage("Aby działać w tle, Chatek potrzebuje lokalnego modelu Vosk (około 50 MB). Mikrofon pozostaje rozpoznawany na telefonie.").setPositiveButton("Pobierz",(d,w)->{
                preparingModel=true;refreshVoice();refreshBackgroundUi();
                new Thread(()->{
                    String error=null;try{PolishModel.prepare(getApplicationContext(),msg->ui.post(()->{if(!destroyed)voiceStatus.setText(msg);}));}catch(Exception ex){error=ex.getMessage();}
                    final String result=error;ui.post(()->{if(destroyed)return;preparingModel=false;refreshVoice();if(result!=null){backgroundRequested=false;voiceStatus.setText("Nie udało się pobrać modelu: "+result);}else if(foreground)continueBackgroundStart();else voiceStatus.setText("Model gotowy. Otwórz aplikację.");refreshBackgroundUi();});
                },"Chatek-Background-Model").start();
            }).setNegativeButton("Anuluj",(d,w)->backgroundRequested=false).setOnCancelListener(d->backgroundRequested=false).show();return;
        }
        backgroundRequested=false;stopVoice();speaker.stop();stopRadio();
        if(!BackgroundAssistantService.startFromActivity(this))Toast.makeText(this,"Nie udało się uruchomić trybu tła. Sprawdź uprawnienia.",Toast.LENGTH_LONG).show();
        refreshBackgroundUi();
    }
    private void stopBackgroundForUi(){
        if(BackgroundAssistantService.active())BackgroundAssistantService.stopFromActivity(this);
    }
    private void refreshBackgroundUi(){
        if(destroyed||backgroundListen==null)return;
        boolean active=BackgroundAssistantService.active();backgroundListen.setText(active?"Zatrzymaj tło":"W tle");backgroundListen.setEnabled(!preparingModel);
        backgroundListen.setContentDescription(active?"Zatrzymaj asystenta w tle":"Uruchom asystenta w tle");
        if(active){voiceStatus.setText("W tle: "+BackgroundAssistantService.status());backgroundListen.setBackground(shape(0xff146a57,12));}
        else {backgroundListen.setBackground(shape(FIELD,12));if(backgroundWasActive)voiceStatus.setText(BackgroundAssistantService.status());}
        backgroundWasActive=active;
        long revision=BackgroundAssistantService.revision();
        if(revision!=backgroundRevision){backgroundRevision=revision;if(foreground&&chat!=null)render(true);}
    }
    private void prepareVoice(boolean continuous){if(PolishModel.ready(this)){if(foreground&&!busy)startVoice(continuous);else voiceStatus.setText("Model jest gotowy. Włącz mikrofon.");return;}if(offline||!connected()){voiceStatus.setText("Włącz Internet, aby pobrać polski model mowy.");return;}new AlertDialog.Builder(this).setTitle("Polski model rozpoznawania mowy").setMessage("Jednorazowe pobranie ok. 50 MB. To model rozpoznawania mowy Vosk, nie model językowy do rozmów. Po instalacji dźwięk jest rozpoznawany na telefonie i nie jest wysyłany do internetu.").setPositiveButton("Pobierz",(d,w)->{preparingModel=true;refreshVoice();new Thread(()->{String error=null;try{PolishModel.prepare(getApplicationContext(),msg->ui.post(()->{if(!destroyed)voiceStatus.setText(msg);}));}catch(Exception e){error=e.getMessage();}final String result=error;ui.post(()->{if(destroyed)return;preparingModel=false;refreshVoice();if(result!=null)voiceStatus.setText("Nie udało się pobrać modelu: "+result);else if(foreground&&!busy)startVoice(continuous);else voiceStatus.setText("Model gotowy. Włącz mikrofon.");});},"Chatek-Model").start();}).setNegativeButton("Anuluj",null).show();}
    private void startVoice(boolean continuous){if(testingMic)return;stopBackgroundForUi();stopRadio();stopVoice();speaker.stop();if(continuous)speaker.warmUp();final int generation=++voiceGeneration;voiceStatus.setText("Ładowanie nasłuchu…");voice=new VoiceCapture(this,new VoiceCapture.Listener(){public void status(String msg){if(generation==voiceGeneration&&!destroyed)voiceStatus.setText(msg);}public void partial(String value){if(generation==voiceGeneration&&!value.isEmpty()&&!busy)voiceStatus.setText("Słyszę: "+value);}public void question(String value){if(generation!=voiceGeneration||!foreground||destroyed)return;if(busy){resumeVoice();return;}voiceQuestion=true;voiceStatus.setText("Usłyszano: "+value);submit(value);}public void wake(){if(generation==voiceGeneration&&foreground){if(prefs().getBoolean("barge",false)){replyCycle++;speaker.stop();if(voice!=null)voice.interruptOnly(false);}voiceStatus.setText("Słucham pytania.");}}public void wakeOnly(){if(generation!=voiceGeneration||!foreground||destroyed||voice==null)return;if(busy){resumeVoice();return;}promptQuestion(generation);}public void ended(){if(generation!=voiceGeneration||destroyed)return;voice=null;refreshVoice();}});voice.settings(prefs().getString("wakeName","Chatek"),prefs().getString("wakeAliases",""),prefs().getInt("silenceMs",900),MicSettings.read(prefs()));voice.start(continuous,wake.isChecked());refreshVoice();}
    private void promptQuestion(int generation){
        final VoiceCapture active=voice;if(active==null||!active.running())return;
        int cycle=++replyCycle;speaker.stop();active.interruptOnly(false);voiceStatus.setText("Usłyszano imię — Słucham…");
        speaker.speakPrompt("Słucham.",()->ui.postDelayed(()->{
            if(cycle!=replyCycle||generation!=voiceGeneration||destroyed||!foreground||busy||voice!=active||!active.running())return;
            int seconds=WakeDetector.clampQuestionSeconds(prefs().getInt("wakeQuestionSeconds",20));voiceStatus.setText("Słucham pytania ("+seconds+" s)…");active.resumeQuestion(WakeDetector.questionMillis(seconds));
        },180));
    }
    private void refreshVoice(){boolean active=voice!=null&&voice.running();mic.setEnabled(!preparingModel);listen.setEnabled(!preparingModel);if(backgroundListen!=null)backgroundListen.setEnabled(!preparingModel);mic.setText(active&&!voice.continuous()?"Stop":"Pytanie");listen.setText(active&&voice.continuous()?"Zakończ":"Asystent");if(active&&voice.continuous()&&prefs().getBoolean("keepAwake",true))getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);}
    private void stopVoice(){stopWakeTest();voiceGeneration++;if(voice!=null)voice.stop();voice=null;if(voiceStatus!=null){voiceStatus.setText("Mikrofon wyłączony");refreshVoice();}}
    private void resumeVoice(){resumeVoice(false);}
    private void resumeVoice(boolean continuation){if(destroyed||!foreground||busy)return;if(voice!=null&&voice.running()){voice.interruptOnly(false);if(continuation&&voice.continuous()&&wake.isChecked()&&prefs().getBoolean("followUpVoice",true)){voice.resumeFollowUp(30000);voiceStatus.setText("Powiedz „więcej” lub „"+prefs().getString("wakeName","Chatek")+"”");}else{voice.resume();voiceStatus.setText(voice.continuous()&&wake.isChecked()?"Czekam na „"+prefs().getString("wakeName","Chatek")+"”…":"Wznawiam nasłuch…");}}else voiceStatus.setText("Mikrofon wyłączony");refreshVoice();}
    @Override protected void onResume(){super.onResume();foreground=true;if(schedulePermissionPending){schedulePermissionPending=false;if(ScheduleManager.exact(this)){ScheduleManager.reconcile(this);Toast.makeText(this,"Dokładne alarmy dostępne. Możesz ustawić termin.",Toast.LENGTH_LONG).show();}}BackgroundAssistantService.observe(this::refreshBackgroundUi);refreshBackgroundUi();if(backgroundRequested&&!backgroundPermissionPending)ui.post(()->continueBackgroundStart());}
    @Override protected void onPause(){BackgroundAssistantService.observe(null);foreground=false;replyCycle++;stopVoice();stopRadio();if(speaker!=null)speaker.stop();super.onPause();}
    private void openBrowser(String url){try{if(!url.startsWith("https://"))throw new Exception();startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(Exception e){Toast.makeText(this,"Nie udało się otworzyć adresu.",Toast.LENGTH_SHORT).show();}}
    private void openSearch(String q){if(q==null||q.trim().isEmpty())return;new AlertDialog.Builder(this).setTitle("Otworzyć wyszukiwarkę?").setMessage("Zapytanie zostanie wysłane do wyszukiwarki Brave w przeglądarce internetowej.").setPositiveButton("Otwórz",(d,w)->openBrowser("https://search.brave.com/search?q="+WebEngine.enc(q))).setNegativeButton("Anuluj",null).show();}
    private void menu(){String[] choices={"Nowa rozmowa","Tematy i narzędzia","Ustawienia asystenta","Diagnostyka","Kamera i gesty • bot WWW","Zapisane strony ("+store.saved.size()+")","Historia rozmów","Pozostałe opcje"};new AlertDialog.Builder(this).setTitle("Chatek AI 2.7").setItems(choices,(d,i)->{switch(i){case 0:if(!busy)new AlertDialog.Builder(this).setTitle("Rozpocząć nową rozmowę?").setMessage("Obecna rozmowa zostanie w archiwum. Możesz do niej wrócić przez Historię rozmów.").setPositiveButton("Nowa rozmowa",(a,b)->{stopBackgroundForUi();speaker.stop();stopVoice();store.newConversation();newsItems.clear();newsOffset=0;pin("");render(false);}).setNegativeButton("Anuluj",null).show();break;case 1:toolsDialog();break;case 2:settingsDialog();break;case 3:diagnostics();break;case 4:webBot();break;case 5:showSaved();break;case 6:historyDialog("");break;default:oldMenu();}}).show();}
    private void topic(String topic){switch(topic){case "Alarmy i przypomnienia":scheduleDialog();break;case "Lokalizacja GPS":gpsDialog();break;case "Przepisy":promptTopic("Przepisy","np. przepis na naleśniki","przepis na ");break;case "Mecze":submit("mecze dzisiaj");break;case "Filmy":submit("najnowsze filmy");break;case "Seriale":submit("najnowsze seriale");break;case "Muzyka":submit("najnowsza muzyka");break;case "Gry":submit("najnowsze gry");break;case "Kraje i kultury":promptTopic("Kraje i kultury","np. Japonia","informacje o kraju ");break;case "Wiadomości":submit("Wiadomości z Polski");break;case "Pogoda":submit("Pogoda");break;case "Wydarzenia":submit("Wydarzenia");break;case "Kalkulator":calculator();break;case "Przelicznik":converter();break;case "Radio":radioDialog();break;case "Imię asystenta":case "Ustawienia":settingsDialog();break;case "Kamera i gesty":webBot();break;case "Diagnostyka":diagnostics();break;case "Ciekawostka":case "Ciekawostka dnia":submit("ciekawostka dnia");break;case "Horoskop":horoscopeDialog();break;case "Moneta":submit("rzuć monetą");break;case "Kostka":submit("rzuć kostką");break;case "Losowanie i daty":utilityDialog();break;case "Atrakcje":submit("atrakcje");break;case "Notatki":submit("notatki");break;case "Lista zakupów":submit("lista zakupów");break;case "Zadania":submit("zadania");break;}}
    private void horoscopeDialog(){
        if(busy){Toast.makeText(this,"Trwa wyszukiwanie.",Toast.LENGTH_SHORT).show();return;}
        String[] names=new String[13];names[0]="Wszystkie znaki";System.arraycopy(DailyEntertainment.SIGNS,0,names,1,12);
        new AlertDialog.Builder(this).setTitle("Horoskop dnia").setItems(names,(d,i)->submit(i==0?"horoskop dla wszystkich":"horoskop dla "+names[i])).setNegativeButton("Anuluj",null).show();
    }
    private void toolsDialog(){
        String[] groups={"Codziennie i organizacja","Wiedza i informacje","Rozrywka i multimedia","Obliczenia i pozostałe"};
        String[][] items={{"Alarmy i przypomnienia","Lokalizacja GPS","Pogoda","Przepisy","Wydarzenia","Atrakcje","Notatki","Lista zakupów","Zadania"},{"Wiadomości","Kraje i kultury","Ciekawostka dnia","Mecze"},{"Filmy","Seriale","Muzyka","Gry","Radio","Horoskop","Moneta","Kostka"},{"Kalkulator","Przelicznik","Losowanie i daty","Kamera i gesty","Diagnostyka"}};
        new AlertDialog.Builder(this).setTitle("Co chcesz zrobić?").setItems(groups,(d,i)->new AlertDialog.Builder(this).setTitle(groups[i]).setItems(items[i],(a,b)->topic(items[i][b])).setNegativeButton("Wróć",(a,b)->toolsDialog()).show()).setNegativeButton("Zamknij",null).show();
    }
    private void utilityDialog(){
        String[] commands={"Wylosuj liczbę od 1 do 100","Rzuć 2 kostkami","Ile dni do nowego roku","Jaka będzie data za 30 dni","Ile to dwa tysiące plus pięćset","500 zł po rabacie 15 procent","Przelicz trzy kilometry na metry","Ile procent stanowi 25 z 200"};
        new AlertDialog.Builder(this).setTitle("Przykładowe polecenia offline").setItems(commands,(d,i)->submit(commands[i])).setNegativeButton("Zamknij",null).show();
    }
    private void promptTopic(String title,String hint,String prefix){
        EditText e=new EditText(this);e.setSingleLine(true);e.setHint(hint);
        new AlertDialog.Builder(this).setTitle(title).setView(e).setPositiveButton("Szukaj",(d,w)->{String q=e.getText().toString().trim();if(!q.isEmpty())submit(q.toLowerCase(Locale.ROOT).startsWith(prefix)?q:prefix+q);}).setNegativeButton("Anuluj",null).show();
    }
    private void exactPermission(){
        if(Build.VERSION.SDK_INT<31||ScheduleManager.exact(this))return;
        try{schedulePermissionPending=true;startActivity(new Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName())));}
        catch(Exception e){schedulePermissionPending=false;Toast.makeText(this,"Otwórz Ustawienia Androida → Specjalny dostęp → Alarmy i przypomnienia.",Toast.LENGTH_LONG).show();}
    }
    private void notificationPermission(){
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},105);return;}
        try{startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName()));}catch(Exception ignored){}
    }
    private void scheduleDialog(){
        ScheduleManager.ensureChannels(this);LinearLayout p=dialogPanel();ScrollView sv=new ScrollView(this);sv.addView(p);
        boolean exact=ScheduleManager.exact(this),alerts=ScheduleManager.alerts(this);
        p.addView(text("Dokładne alarmy: "+(exact?"dozwolone":"brak zgody")+"\nPowiadomienia: "+(alerts?"włączone":"brak zgody"),14,exact&&alerts?ACCENT:FG,true));
        if(!exact)p.addView(btn("Zezwól na dokładne alarmy",true,this::exactPermission));
        if(!alerts)p.addView(btn("Włącz powiadomienia alarmów",true,this::notificationPermission));
        CheckBox aloudReminders=option(p,"Czytaj treść przypomnień na głos (również na blokadzie)",prefs().getBoolean("readReminderAtDue",false));aloudReminders.setOnCheckedChangeListener((b,v)->prefs().edit().putBoolean("readReminderAtDue",v).apply());
        gap(p,8);p.addView(text("Powiedz: „Ustaw budzik jutro o 7:30”, „Minutnik na 5 minut” lub „Przypomnij mi za 10 minut o herbacie”. Terminy działają bez nasłuchu; dźwięk zależy od głośności alarmu i ustawień telefonu.",12,MUTED,false));
        EditText command=field(p,"Ustaw termin","",false);command.setHint("np. budzik codziennie o 7:00");
        final AlertDialog[] holder={null};
        p.addView(btn("Ustaw",true,()->{String value=command.getText().toString().trim();if(ScheduleCommand.parse(value,java.time.ZonedDateTime.now())==null){Toast.makeText(this,"Wpisz polecenie budzika, minutnika lub przypomnienia.",Toast.LENGTH_SHORT).show();return;}if(holder[0]!=null)holder[0].dismiss();submit(value);}));
        p.addView(btn("Wybierz godzinę budzika",false,()->{java.time.LocalTime now=java.time.LocalTime.now();new TimePickerDialog(this,(v,h,m)->{if(holder[0]!=null)holder[0].dismiss();submit(String.format(Locale.ROOT,"ustaw budzik o %02d:%02d",h,m));},now.getHour(),now.getMinute(),true).show();}));
        gap(p,10);p.addView(text("Aktywne terminy",16,FG,true));
        List<ScheduleManager.Entry> entries=ScheduleManager.list(this);if(entries.isEmpty())p.addView(text("Brak ustawionych terminów.",13,MUTED,false));
        for(ScheduleManager.Entry e:entries){LinearLayout item=row();TextView t=text(e.display(),13,FG,false);item.addView(t,new LinearLayout.LayoutParams(0,-2,1));item.addView(btn("Anuluj",false,()->{new AlertDialog.Builder(this).setTitle("Anulować termin "+e.id+"?").setPositiveButton("Tak",(d,w)->{ScheduleManager.cancel(this,e.id);if(holder[0]!=null)holder[0].dismiss();scheduleDialog();}).setNegativeButton("Nie",null).show();}),new LinearLayout.LayoutParams(dp(95),dp(40)));p.addView(item);gap(p,6);}
        holder[0]=new AlertDialog.Builder(this).setTitle("Alarmy i przypomnienia").setView(sv).setNegativeButton("Zamknij",null).create();holder[0].show();
    }
    private void gpsDialog(){
        String state=DeviceLocation.allowed(this)?"Włączona (na żądanie)":"Wyłączona lub brak zgody";
        LinearLayout p=dialogPanel();p.addView(text("GPS: "+state,15,FG,true));gap(p,6);
        p.addView(text("Po zezwoleniu Chatek pobiera położenie tylko przy pytaniu o lokalizację, miejsca w pobliżu lub trasę. W trybie Internet współrzędne mogą zostać przesłane do usług OpenStreetMap, OSRM lub map. Link do mapy może pozostać w historii. Nie ma śledzenia ciągłego. Po zmianie zgody uruchom ponownie W tle.",12,MUTED,false));gap(p,10);
        final AlertDialog[] holder={null};
        p.addView(btn("Zezwól na lokalizację",true,()->{if(holder[0]!=null)holder[0].dismiss();if(DeviceLocation.permitted(this)){prefs().edit().putBoolean("gpsEnabled",true).apply();if(BackgroundAssistantService.active())stopBackgroundForUi();Toast.makeText(this,"GPS włączony. Włącz ponownie W tle, jeśli potrzebujesz lokalizacji przy blokadzie.",Toast.LENGTH_LONG).show();}else requestPermissions(new String[]{android.Manifest.permission.ACCESS_COARSE_LOCATION,android.Manifest.permission.ACCESS_FINE_LOCATION},104);}));
        p.addView(btn("Wyłącz GPS w Chatek",false,()->{prefs().edit().putBoolean("gpsEnabled",false).apply();if(BackgroundAssistantService.active())stopBackgroundForUi();if(holder[0]!=null)holder[0].dismiss();Toast.makeText(this,"GPS w Chatek wyłączony.",Toast.LENGTH_SHORT).show();}));
        p.addView(btn("Ustawienia lokalizacji Androida",false,()->{try{startActivity(new Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS));}catch(Exception ignored){}}));gap(p,10);
        for(String q:new String[]{"Gdzie jestem?","Restauracje w pobliżu","Apteki w pobliżu","Wydarzenia w pobliżu","Jak dojechać do Warszawy?","Jak dojechać z Łodzi do Krakowa?"})p.addView(btn(q,false,()->{if(holder[0]!=null)holder[0].dismiss();submit(q);}));
        ScrollView sv=new ScrollView(this);sv.addView(p);holder[0]=new AlertDialog.Builder(this).setTitle("Lokalizacja i trasy").setView(sv).setNegativeButton("Zamknij",null).create();holder[0].show();
    }
    private void webBot(){if(offline){Toast.makeText(this,"Moduł WWW wymaga trybu Internet.",Toast.LENGTH_LONG).show();return;}new AlertDialog.Builder(this).setTitle("Kamera i gesty • bot WWW").setMessage("Otworzę Twoją stronę torsteinwiking.pl/bot/ w Chatek. Funkcje kamery i gestów należą do osobnej sesji witryny, nie sterują natywnym czatem. Dostęp do kamery i mikrofonu wymaga osobnej zgody.").setPositiveButton("Otwórz moduł",(d,w)->{stopBackgroundForUi();startActivity(new Intent(this,BotWebActivity.class));}).setNegativeButton("Anuluj",null).show();}
    private EditText field(LinearLayout panel,String label,String initial,boolean secret){panel.addView(text(label,13,FG,true));EditText e=new EditText(this);e.setText(initial);e.setSingleLine(true);if(secret)e.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);e.setTextColor(FG);e.setHintTextColor(MUTED);e.setBackground(outline(FIELD,8));e.setPadding(dp(10),dp(10),dp(10),dp(10));panel.addView(e);gap(panel,8);return e;}
    private Spinner pick(LinearLayout panel,String title,String[] values,int chosen){panel.addView(text(title,13,FG,true));Spinner sp=new Spinner(this);ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,values);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);sp.setAdapter(a);sp.setSelection(Math.max(0,Math.min(values.length-1,chosen)));panel.addView(sp,new LinearLayout.LayoutParams(-1,dp(48)));return sp;}
    private CheckBox option(LinearLayout panel,String name,boolean checked){CheckBox c=new CheckBox(this);c.setText(name);c.setTextColor(FG);c.setChecked(checked);panel.addView(c);return c;}
    private LinearLayout dialogPanel(){LinearLayout p=vert();p.setPadding(dp(20),dp(10),dp(20),dp(14));return p;}
    private String nameHint(String name){
        List<String> variants=WakeNames.variants(name);String label=name.trim().isEmpty()?"Chatek":name.trim();
        return "Przykład: „"+label+", która godzina?”"+(variants.size()>1?"\nRozpoznawane formy: "+String.join(", ",variants.subList(0,Math.min(5,variants.size())))+".":"\nMożesz nauczyć aplikację własnej wymowy.");
    }
    private void stopWakeTest(){wakeTestCycle++;if(wakeTest!=null){wakeTest.stop();wakeTest=null;}}
    private void testWake(EditText name,EditText aliases,TextView status,SpeechSignal.Config config){
        stopWakeTest();if(!foreground||destroyed||testingMic)return;
        if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=android.content.pm.PackageManager.PERMISSION_GRANTED){status.setText("Najpierw włącz Pytanie i zezwól na mikrofon.");return;}
        if(!PolishModel.ready(this)){status.setText("Najpierw pobierz polski model mowy przez przycisk Pytanie.");return;}
        final int cycle=++wakeTestCycle;status.setText("Powiedz tylko: „"+name.getText().toString().trim()+"”");
        wakeTest=new VoiceCapture(this,new VoiceCapture.Listener(){
            public void status(String msg){if(cycle==wakeTestCycle&&!destroyed)status.setText(msg);}
            public void partial(String text){if(cycle==wakeTestCycle&&!text.isEmpty())status.setText("Słyszę: "+text);}
            public void question(String heard){if(cycle!=wakeTestCycle||destroyed)return;String h=heard.trim();if(HistoryIndex.normalize(h).length()<2){status.setText("Nie rozpoznano hasła. Spróbuj ponownie.");return;}
                if(HistoryIndex.normalize(h).split(" ").length>5){status.setText("Rozpoznano dłuższą wypowiedź. Powiedz wyłącznie hasło.");return;}
                WakeDetector detector=new WakeDetector(name.getText().toString(),aliases.getText().toString());
                if(detector.isStandalone(h)){status.setText("Rozpoznano hasło: „"+h+"”. Wywołanie działa. Zapisz ustawienia.");return;}
                new AlertDialog.Builder(MainActivity.this).setTitle("Zapamiętać wymowę?").setMessage("Usłyszano „"+h+"”. Czy to było wybrane imię?").setPositiveButton("Tak, dodaj",(d,w)->{aliases.setText(WakePhrase.addAlias(aliases.getText().toString(),h));status.setText("Dodano „"+h+"”. Zapisz ustawienia.");}).setNegativeButton("Nie",(d,w)->status.setText("Wariant nie został dodany. Spróbuj ponownie.")).show();}
            public void ended(){if(cycle==wakeTestCycle)wakeTest=null;}
        });
        wakeTest.settings(name.getText().toString(),"",prefs().getInt("silenceMs",900),config);wakeTest.startCalibration();
        ui.postDelayed(()->{if(cycle==wakeTestCycle&&wakeTest!=null){stopWakeTest();status.setText("Nie rozpoznano hasła w ciągu 15 sekund. Spróbuj ponownie.");}},15000);
    }
    private void settingsDialog(){if(busy)return;final boolean wasBackground=BackgroundAssistantService.active();final boolean wasListening=voice!=null&&voice.running()&&voice.continuous();stopBackgroundForUi();stopVoice();speaker.stop();speaker.listVoices(()->{if(destroyed||!foreground)return;LinearLayout p=dialogPanel();ScrollView sv=new ScrollView(this);sv.addView(p);EditText city=field(p,"Domyślna miejscowość (pogoda i wydarzenia)",prefs().getString("city","Łódź"),false);String[] news={"Google News","Polsat News"};Spinner provider=pick(p,"Źródło nagłówków",news,prefs().getString("newsProvider","Google News").equals("Polsat News")?1:0);
        EditText name=field(p,"Imię asystenta / słowo wywołania",prefs().getString("wakeName","Chatek"),false);
        String[] presetNames=WakeNames.names();
        Button chooseName=btn("Wybierz imię ("+presetNames.length+" propozycji)",false,()->new AlertDialog.Builder(this).setTitle("Wybierz imię asystenta").setItems(presetNames,(dialog,index)->{if(!name.getText().toString().equals(presetNames[index]))name.setText(presetNames[index]);}).setNegativeButton("Anuluj",null).show());
        p.addView(chooseName);gap(p,6);
        p.addView(text("Wybrane imię i jego odmiany działają w mowie, w czacie i w tle. Możesz też wpisać własne.",12,MUTED,false));gap(p,8);
        CheckBox useWake=option(p,"Wymagaj hasła wywołania",wake.isChecked());
        EditText aliases=field(p,"Warianty wymowy (oddziel przecinkiem)",prefs().getString("wakeAliases",""),false);aliases.setHint("np. buzia, bu sia");
        TextView testStatus=text(nameHint(name.getText().toString()),12,MUTED,false);p.addView(testStatus);
        final java.util.concurrent.atomic.AtomicReference<SpeechSignal.Config> audioDraft=new java.util.concurrent.atomic.AtomicReference<>(MicSettings.read(prefs()));
        Button learn=btn("🎙 Naucz / sprawdź wymowę hasła",false,()->testWake(name,aliases,testStatus,audioDraft.get()));p.addView(learn,new LinearLayout.LayoutParams(-1,dp(43)));gap(p,8);
        name.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int before,int count){stopWakeTest();aliases.setText("");useWake.setChecked(true);testStatus.setText(nameHint(s.toString()));}public void afterTextChanged(android.text.Editable e){}});
        int initialWait=WakeDetector.clampQuestionSeconds(prefs().getInt("wakeQuestionSeconds",20));
        TextView questionTimeoutLabel=text("Czas na pytanie po „Słucham”: "+initialWait+" s",14,FG,true);p.addView(questionTimeoutLabel);
        SeekBar questionTimeout=new SeekBar(this);questionTimeout.setMax(23);questionTimeout.setProgress(Math.round((initialWait-5)/5f));p.addView(questionTimeout);
        questionTimeout.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int v,boolean u){questionTimeoutLabel.setText("Czas na pytanie po „Słucham”: "+(5+5*v)+" s");}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});
        p.addView(text("Od 5 do 120 sekund. Czas zaczyna płynąć po komunikacie „Słucham”. Działa również w tle.",12,MUTED,false));gap(p,8);
        CheckBox directMore=option(p,"Po odpowiedzi: rozpoznawaj samo „więcej” przez 30 sekund",prefs().getBoolean("followUpVoice",true));
        CheckBox offerMore=option(p,"Czytaj: „Mam więcej informacji. Powiedz więcej”",prefs().getBoolean("offerMoreVoice",true));
        CheckBox englishWiki=option(p,"Szukaj też w angielskiej Wikipedii i tłumacz na polski",prefs().getBoolean("englishWiki",true));p.addView(text("Tekst zapytania i wybrane fragmenty angielskich źródeł mogą trafiać do internetowych usług tłumaczeniowych. Bez klucza API, dostępność i limity zależą od usług.",12,MUTED,false));Spinner afterAnswer=pick(p,"Po odpowiedzi głosowej",new String[]{"Wróć do nasłuchu hasła","Wyłącz mikrofon"},prefs().getBoolean("oneVoiceAnswer",false)?1:0);CheckBox typed=option(p,"Czytaj również odpowiedzi na pytania wpisane",prefs().getBoolean("readTyped",false));CheckBox awake=option(p,"Nie wygaszaj ekranu w rozmowie na żywo",prefs().getBoolean("keepAwake",true));CheckBox barge=option(p,"Przerywanie lektora hasłem (zalecane słuchawki)",prefs().getBoolean("barge",false));p.addView(text("Domyślnie mikrofon milczy podczas lektora. Przy przerywaniu głosem wymagane jest hasło.",12,MUTED,false));
        List<String> voices=new ArrayList<>();voices.add("Automatyczny głos polski");voices.addAll(speaker.voices());String selected=prefs().getString("ttsVoice","");Spinner voicePick=pick(p,"Głos lokalny",voices.toArray(new String[0]),Math.max(0,voices.indexOf(selected)));
        TextView pace=text("Tempo: "+prefs().getFloat("ttsRate",1f)+"×",13,FG,true);p.addView(pace);SeekBar rate=new SeekBar(this);rate.setMax(100);rate.setProgress(Math.round(prefs().getFloat("ttsRate",1f)*100)-60);p.addView(rate);rate.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int v,boolean u){pace.setText("Tempo: "+String.format(Locale.ROOT,"%.2f",(v+60)/100f)+"×");}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});
        TextView silenceLabel=text("Cisza do końca pytania: "+prefs().getInt("silenceMs",900)+" ms",13,FG,true);p.addView(silenceLabel);SeekBar silence=new SeekBar(this);silence.setMax(20);silence.setProgress((prefs().getInt("silenceMs",900)-500)/100);p.addView(silence);silence.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int v,boolean u){silenceLabel.setText("Cisza do końca pytania: "+(500+v*100)+" ms");}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});
        p.addView(text("Czułość mikrofonu",18,FG,true));addMicControls(p,audioDraft);
        p.addView(text("Opcjonalne integracje",18,FG,true));EditText key=field(p,"Ticketmaster • Consumer Key",prefs().getString("tmKey",""),true);EditText worker=field(p,"Worker HTTPS • własny endpoint",prefs().getString("worker",""),false);worker.setHint("https://twoj-bot.workers.dev/search");EditText token=field(p,"Worker • token Bearer",prefs().getString("workerToken",""),true);CheckBox useWorker=option(p,"Używaj Workera do ogólnych wyszukiwań",prefs().getBoolean("workerEnabled",false));p.addView(text("Worker otrzymuje tekst pytania POST JSON i token Bearer. Obsługiwane są listy results lub items. Ustaw tylko swój zaufany endpoint.",12,MUTED,false));
        AlertDialog config=new AlertDialog.Builder(this).setTitle("Ustawienia").setView(sv).setPositiveButton("Zapisz",(d,w)->{String word=name.getText().toString().trim();if(QuestionAnswer.normalize(word).length()<2)word="Chatek";String town=city.getText().toString().trim();if(town.isEmpty())town="Łódź";String url=worker.getText().toString().trim();boolean enabled=useWorker.isChecked()&&url.startsWith("https://");String vn=voicePick.getSelectedItemPosition()==0?"":String.valueOf(voicePick.getSelectedItem());float speed=(rate.getProgress()+60)/100f;MicSettings.write(prefs().edit(),audioDraft.get()).putString("city",town).putString("newsProvider",String.valueOf(provider.getSelectedItem())).putString("wakeName",word).putString("wakeAliases",WakePhrase.normalizeAliases(aliases.getText().toString())).putBoolean("wake",useWake.isChecked()).putBoolean("followUpVoice",directMore.isChecked()).putBoolean("offerMoreVoice",offerMore.isChecked()).putBoolean("readTyped",typed.isChecked()).putBoolean("englishWiki",englishWiki.isChecked()).putBoolean("oneVoiceAnswer",afterAnswer.getSelectedItemPosition()==1).putBoolean("keepAwake",awake.isChecked()).putBoolean("barge",barge.isChecked()).putString("ttsVoice",vn).putFloat("ttsRate",speed).putInt("silenceMs",500+silence.getProgress()*100).putInt("wakeQuestionSeconds",5+5*questionTimeout.getProgress()).putString("tmKey",key.getText().toString().trim()).putString("worker",url).putString("workerToken",token.getText().toString().trim()).putBoolean("workerEnabled",enabled).apply();speaker.configure(vn,speed);refreshMicLabel();wake.setText("Hasło "+word);wake.setChecked(useWake.isChecked());Toast.makeText(this,"Ustawienia zapisane",Toast.LENGTH_SHORT).show();}).setNegativeButton("Anuluj",null).create();config.setOnDismissListener(d->{stopWakeTest();restoreMicMode(wasBackground,wasListening);});config.show();});}
    private String micLabel(){return "Czułość · "+String.format(new Locale("pl","PL"),"%.1f",MicSettings.read(prefs()).maxGain)+"×";}
    private void refreshMicLabel(){if(micSettingsButton!=null)micSettingsButton.setText(micLabel());}
    private void addMicControls(LinearLayout p,java.util.concurrent.atomic.AtomicReference<SpeechSignal.Config> audioDraft){
        SpeechSignal.Config initial=audioDraft.get();
        TextView gainLabel=text("",13,FG,true);p.addView(gainLabel);
        SeekBar gain=new SeekBar(this);gain.setMax(MicSettings.maxProgress());gain.setProgress(MicSettings.gainProgress(initial.maxGain));p.addView(gain);
        TextView detectionLabel=text("",13,FG,true);p.addView(detectionLabel);
        SeekBar detection=new SeekBar(this);detection.setMax(100);detection.setProgress(initial.sensitivity);p.addView(detection);
        CheckBox automatic=option(p,"Automatyczne wzmocnienie i regulacja głośnej mowy",initial.automatic);
        Spinner micSource=pick(p,"Źródło dźwięku",new String[]{"Rozpoznawanie mowy (zalecane)","Zwykły mikrofon"},initial.source);
        Runnable updateAudioDraft=()->{SpeechSignal.Config c=new SpeechSignal.Config(MicSettings.sliderGain(gain.getProgress()),detection.getProgress(),automatic.isChecked(),micSource.getSelectedItemPosition());audioDraft.set(c);gainLabel.setText("Wzmocnienie maks.: "+String.format(new Locale("pl","PL"),"%.1f",c.maxGain)+"×");detectionLabel.setText("Czułość cichej mowy: "+c.sensitivity+"%");};
        SeekBar.OnSeekBarChangeListener changeAudio=new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int v,boolean u){updateAudioDraft.run();}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}};
        gain.setOnSeekBarChangeListener(changeAudio);detection.setOnSeekBarChangeListener(changeAudio);
        automatic.setOnCheckedChangeListener((b,v)->updateAudioDraft.run());
        micSource.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> v,View w,int i,long id){updateAudioDraft.run();}public void onNothingSelected(AdapterView<?> v){}});
        updateAudioDraft.run();
        pair(p,btn("Cichy głos · 6×",false,()->{gain.setProgress(MicSettings.gainProgress(6f));detection.setProgress(95);automatic.setChecked(true);}),btn("Bardzo cicho · 10×",false,()->{gain.setProgress(MicSettings.gainProgress(10f));detection.setProgress(100);automatic.setChecked(true);}));
        gap(p,6);p.addView(btn("Maksymalna · 16×",false,()->{gain.setProgress(MicSettings.maxProgress());detection.setProgress(100);automatic.setChecked(true);}));
        gap(p,6);
        p.addView(text("Wzmocnienie programowe 0,5–16×. Wysokie wartości mogą wzmacniać szum. Zmniejsz wzmocnienie lub czułość, jeśli asystent reaguje na otoczenie. Z tych ustawień korzysta także tryb tła.",12,MUTED,false));gap(p,8);
        Button testMic=btn("Test cichej mowy",false,()->micTest(audioDraft.get()));p.addView(testMic);gap(p,12);
    }
    private void restoreMicMode(boolean wasBackground,boolean wasListening){
        if(!wasBackground&&!wasListening)return;
        ui.postDelayed(()->{Runnable restore=()->{if(foreground&&!destroyed&&!busy&&voice==null){if(wasBackground){backgroundRequested=true;continueBackgroundStart();}else prepareVoice(true);}};
            if(testingMic)afterMicTest=restore;else restore.run();},550);
    }
    private void quickMicDialog(){
        if(busy||preparingModel||testingMic||!foreground)return;
        boolean wasBackground=BackgroundAssistantService.active(),wasListening=voice!=null&&voice.running()&&voice.continuous();
        stopBackgroundForUi();stopVoice();speaker.stop();
        java.util.concurrent.atomic.AtomicReference<SpeechSignal.Config> draft=new java.util.concurrent.atomic.AtomicReference<>(MicSettings.read(prefs()));
        LinearLayout p=dialogPanel();ScrollView sv=new ScrollView(this);sv.addView(p);addMicControls(p,draft);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Czułość mikrofonu").setView(sv)
            .setPositiveButton("Zapisz",(d,w)->{MicSettings.write(prefs().edit(),draft.get()).apply();refreshMicLabel();Toast.makeText(this,"Czułość zapisana",Toast.LENGTH_SHORT).show();})
            .setNegativeButton("Anuluj",null).create();
        dialog.setOnDismissListener(d->restoreMicMode(wasBackground,wasListening));dialog.show();
    }
    private void calculator(){LinearLayout p=dialogPanel();EditText value=field(p,"Działanie", "",false);value.setHint("20*(4+2), 20% z 150, dwa do potęgi trzy");TextView out=text("0",27,ACCENT,true);p.addView(out);Button equals=btn("Oblicz",true,()->{try{out.setText(AssistantMath.fmt(AssistantMath.calculate(value.getText().toString())));}catch(Exception e){out.setText(e.getMessage()==null?"Nieprawidłowe działanie":e.getMessage());}});p.addView(equals);Button read=btn("Odczytaj wynik",false,()->readAloud(out.getText().toString()));gap(p,8);p.addView(read);new AlertDialog.Builder(this).setTitle("Kalkulator offline").setView(p).setPositiveButton("Zamknij",null).show();}
    private void converter(){LinearLayout p=dialogPanel();Spinner group=pick(p,"Rodzaj",AssistantMath.GROUPS,0);EditText value=field(p,"Wartość","1",false);value.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL|android.text.InputType.TYPE_NUMBER_FLAG_SIGNED);Spinner from=pick(p,"Z",AssistantMath.UNITS[0],2),to=pick(p,"Na",AssistantMath.UNITS[0],1);TextView out=text("",25,ACCENT,true);p.addView(out);group.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> v,View w,int i,long id){for(Spinner sp:new Spinner[]{from,to}){ArrayAdapter<String>a=new ArrayAdapter<>(MainActivity.this,android.R.layout.simple_spinner_item,AssistantMath.UNITS[i]);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);sp.setAdapter(a);}to.setSelection(1);}public void onNothingSelected(AdapterView<?> v){}});Button calc=btn("Przelicz",true,()->{try{double x=Double.parseDouble(value.getText().toString().replace(',','.'));int g=group.getSelectedItemPosition();double y=AssistantMath.convert(g,from.getSelectedItemPosition(),to.getSelectedItemPosition(),x);out.setText(AssistantMath.fmt(y)+" "+to.getSelectedItem());}catch(Exception e){out.setText("Nieprawidłowa wartość");}});Button swap=btn("⇄ Zamień jednostki",false,()->{int a=from.getSelectedItemPosition();from.setSelection(to.getSelectedItemPosition());to.setSelection(a);});pair(p,swap,calc);new AlertDialog.Builder(this).setTitle("Przelicznik offline").setView(p).setPositiveButton("Zamknij",null).show();}
    private void radioDialog(){if(offline){Toast.makeText(this,"Radio wymaga Internetu.",Toast.LENGTH_SHORT).show();return;}String[] stations={"Polskie Radio Jedynka","Polskie Radio Trójka","Własny strumień HTTPS","Zatrzymaj radio"};new AlertDialog.Builder(this).setTitle("Radio internetowe").setItems(stations,(d,i)->{if(i==3){stopRadio();return;}if(i==2){LinearLayout p=dialogPanel();EditText url=field(p,"Adres strumienia audio HTTPS","",false);new AlertDialog.Builder(this).setTitle("Własny strumień").setView(p).setPositiveButton("Odtwórz",(a,b)->playRadio("Własne radio",url.getText().toString().trim())).setNegativeButton("Anuluj",null).show();return;}playRadio(stations[i],i==0?"https://stream11.polskieradio.pl/pr1/pr1.sdp/playlist.m3u8":"https://stream13.polskieradio.pl/pr3/pr3.sdp/playlist.m3u8");}).show();}
    private void playRadio(String name,String url){stopBackgroundForUi();if(!url.startsWith("https://")){Toast.makeText(this,"Podaj adres HTTPS",Toast.LENGTH_LONG).show();return;}stopRadio();stopVoice();speaker.stop();radioTitle=name;android.media.MediaPlayer p=new android.media.MediaPlayer();radio=p;try{p.setAudioAttributes(new android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA).setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC).build());p.setOnPreparedListener(m->{if(radio==m){m.start();voiceStatus.setText("▶ "+name+" • zatrzymaj w Radio");}});p.setOnErrorListener((m,a,b)->{if(radio==m){stopRadio();voiceStatus.setText("Nie udało się odtworzyć radia.");}return true;});p.setDataSource(url);p.prepareAsync();voiceStatus.setText("Łączenie z radiem…");}catch(Exception e){stopRadio();voiceStatus.setText("Nie można odtworzyć radia.");}}
    private void stopRadio(){android.media.MediaPlayer p=radio;radio=null;radioTitle="";if(p!=null){try{p.release();}catch(Exception ignored){}if(voiceStatus!=null)voiceStatus.setText("Radio zatrzymane");}}
    private void micTest(){micTest(MicSettings.read(prefs()));}
    private void micTest(SpeechSignal.Config config){
        if(testingMic||!foreground||destroyed)return;
        if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=android.content.pm.PackageManager.PERMISSION_GRANTED){pendingMicTest=config;requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},102);return;}
        pendingMicTest=null;stopBackgroundForUi();stopVoice();speaker.stop();stopRadio();testingMic=true;
        Toast.makeText(this,"Mów cicho przez 3 sekundy",Toast.LENGTH_LONG).show();
        new Thread(()->{
            double rawMax=0,outMax=0,gainMax=0,minThreshold=Double.MAX_VALUE;int activity=0,frames=0,peak=0;String result;android.media.AudioRecord rec=null;
            try{
                Thread.sleep(250);SpeechSignal signal=new SpeechSignal(config);rec=VoiceCapture.openMic(config);rec.startRecording();
                if(rec.getRecordingState()!=android.media.AudioRecord.RECORDSTATE_RECORDING)throw new java.io.IOException();
                short[] data=new short[1600];long end=SystemClock.elapsedRealtime()+3000;
                while(SystemClock.elapsedRealtime()<end&&foreground&&!destroyed){int read=rec.read(data,0,data.length);if(read<0)throw new java.io.IOException();if(read==0)continue;SpeechSignal.Frame f=signal.process(data,read,false);rawMax=Math.max(rawMax,f.rawRms);outMax=Math.max(outMax,f.outputRms);gainMax=Math.max(gainMax,f.gain);minThreshold=Math.min(minThreshold,f.threshold);peak=Math.max(peak,f.peak);frames++;if(f.activity)activity++;}
                result=frames==0?"Test przerwany.":String.format(new Locale("pl","PL"),"Sygnał wejściowy: %.1f dBFS\nPo wzmocnieniu: %.1f dBFS\nMaks. zastosowane wzmocnienie: %.1f×\nAktywność dźwięku: %d%% czasu\n%s%s\n\nTo pomiar sygnału, nie test rozpoznawania słów. Dźwięk nie został zapisany ani wysłany.",SpeechSignal.dbfs(rawMax),SpeechSignal.dbfs(outMax),gainMax,Math.round(100f*activity/frames),activity>0?"Wykryto aktywność.":"Bardzo słaby sygnał — spróbuj zwiększyć czułość lub zmienić źródło dźwięku.",peak>=32000?"\nUwaga: wejście bliskie przesterowania.":"");
            }catch(Exception e){result="Nie udało się uruchomić mikrofonu. Sprawdź uprawnienia lub wybierz inne źródło dźwięku.";}
            finally{if(rec!=null){try{rec.stop();}catch(Exception ignored){}rec.release();}}
            String message=result;ui.post(()->{testingMic=false;Runnable restore=afterMicTest;afterMicTest=null;if(!destroyed&&foreground){AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Test mikrofonu").setMessage(message).setPositiveButton("OK",null).create();dialog.setOnDismissListener(d->{if(restore!=null)restore.run();});dialog.show();}});
        },"Chatek-MicTest").start();
    }
    private void diagnostics(){if(busy)return;String local="Model mowy: "+(PolishModel.ready(this)?"gotowy":"do pobrania")+"\nMikrofon: "+(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)==android.content.pm.PackageManager.PERMISSION_GRANTED?"zgoda przyznana":"brak zgody")+"\nSieć: "+(connected()?"dostępna":"brak")+"\nKalkulator: "+(AssistantMath.calculate("2+3*4")==14?"OK":"błąd");new AlertDialog.Builder(this).setTitle("Diagnostyka").setMessage(local).setNeutralButton("Kopiuj raport",(d,w)->copy(local)).setNegativeButton("Test mikrofonu",(d,w)->micTest()).setPositiveButton("Sprawdź połączenia",(d,w)->{if(offline||!connected()){Toast.makeText(this,"Włącz Internet",Toast.LENGTH_SHORT).show();return;}executeTask("Diagnostyka połączeń",()->{StringBuilder report=new StringBuilder(local);try{report.append("\nGoogle News: ").append(AssistantInfo.news("Polska","Google News").size()).append(" nagłówków");}catch(Exception e){report.append("\nGoogle News: niedostępne");}try{AssistantInfo.weather(prefs().getString("city","Łódź"),"pogoda");report.append("\nOpen-Meteo: odpowiedź odebrana");}catch(Exception e){report.append("\nOpen-Meteo: niedostępne");}try{report.append("\nWyszukiwarki: ").append(WebEngine.search("Polska").size()).append(" wyników");}catch(Exception e){report.append("\nWyszukiwarki: niedostępne");}if(prefs().getBoolean("workerEnabled",false))try{report.append("\nWorker: ").append(WorkerSearch.search(prefs().getString("worker",""),prefs().getString("workerToken",""),"Polska").size()).append(" wyników");}catch(Exception e){report.append("\nWorker: niedostępny");}return new AssistantInfo.Reply(report.toString());});}).show();}
    private void oldMenu(){String[] choices={"Zapisane strony ("+store.saved.size()+")","Wyszukaj w przeglądarce","Wyczyść historię","Wyczyść zapisane strony","O aplikacji"};new AlertDialog.Builder(this).setTitle("Chatek AI").setItems(choices,(d,n)->{switch(n){case 0:showSaved();break;case 1:String q=input.getText().toString().trim();if(q.isEmpty())q=store.lastQuery();if(q.isEmpty())Toast.makeText(this,"Najpierw wpisz zapytanie",Toast.LENGTH_SHORT).show();else openSearch(q);break;case 2:if(!busy)new AlertDialog.Builder(this).setTitle("Usunąć całą historię?").setMessage("Wszystkie rozmowy i ich archiwum zostaną trwale usunięte. Zapisane zakładki pozostaną.").setPositiveButton("Usuń",(x,y)->{stopBackgroundForUi();store.clearHistory();render(false);}).setNegativeButton("Anuluj",null).show();break;case 3:new AlertDialog.Builder(this).setTitle("Usunąć zapisane strony?").setPositiveButton("Usuń",(x,y)->{store.clearSaved();render(false);}).setNegativeButton("Anuluj",null).show();break;case 4:new AlertDialog.Builder(this).setTitle("Chatek AI 2.7").setMessage("Asystent wyszukiwania bez kluczy API, LLM i bez konta. W trybie Internet zapytania trafiają do publicznych wyszukiwarek, a strony pobierane są bezpośrednio. Tryb Offline przeszukuje lokalne dane; do nowych informacji potrzebny jest internet. Nasłuch korzysta z lokalnego rozpoznawania mowy. W trybie Internet rozpoznany tekst pytania może zostać wysłany do wyszukiwarki. Fragmenty są wybierane regułami, nie są generowane przez AI. Strony zabezpieczone, JS lub logowaniem mogą nie być dostępne.").setPositiveButton("OK",null).show();break;}}).show();}
    private void historyDialog(String initial){
        if(busy){Toast.makeText(this,"Najpierw zakończ albo anuluj wyszukiwanie.",Toast.LENGTH_SHORT).show();return;}
        stopVoice();
        LinearLayout panel=dialogPanel();EditText query=new EditText(this);query.setTextColor(FG);query.setHintTextColor(MUTED);query.setHint("Słowo, pytanie, odpowiedź, źródło…");query.setSingleLine(true);query.setText(initial);panel.addView(query);
        TextView info=text("",12,MUTED,false);panel.addView(info);gap(panel,8);ListView list=new ListView(this);panel.addView(list,new LinearLayout.LayoutParams(-1,dp(310)));
        final int[] offset={0};final List<HistoryArchive.Entry> page=new ArrayList<>();final AlertDialog[] holder={null};
        Button back=btn("← Nowsze",false,()->{}),next=btn("Starsze →",false,()->{});
        Runnable refresh=()->{
            page.clear();page.addAll(store.history(query.getText().toString().trim(),HistoryArchive.PAGE+1,offset[0]));
            boolean hasMore=page.size()>HistoryArchive.PAGE;if(hasMore)page.remove(page.size()-1);
            List<String> labels=new ArrayList<>();
            for(HistoryArchive.Entry e:page){String date=e.time==0?"starszy zapis":new java.text.SimpleDateFormat("dd.MM.yyyy HH:mm",new Locale("pl","PL")).format(new Date(e.time));labels.add((e.message.user?"Ty":"Chatek")+" · "+date+" · rozmowa "+e.session+"\n"+WebEngine.limit(e.message.text,230));}
            list.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_list_item_1,labels){@Override public View getView(int pos,View view,android.view.ViewGroup parent){TextView v=(TextView)super.getView(pos,view,parent);v.setTextColor(FG);v.setTextSize(13);v.setPadding(dp(8),dp(10),dp(8),dp(10));return v;}});
            info.setText("Archiwum: "+store.historyCount()+" wiadomości • "+(page.isEmpty()?"Brak wyników":"wyniki "+(offset[0]+1)+"–"+(offset[0]+page.size())));
            back.setEnabled(offset[0]>0);next.setEnabled(hasMore);
        };
        back.setOnClickListener(v->{offset[0]=Math.max(0,offset[0]-HistoryArchive.PAGE);refresh.run();});
        next.setOnClickListener(v->{offset[0]+=HistoryArchive.PAGE;refresh.run();});
        pair(panel,back,next);gap(panel,7);Button find=btn("Szukaj w całej historii",true,()->{offset[0]=0;refresh.run();});panel.addView(find,new LinearLayout.LayoutParams(-1,dp(44)));
        query.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);query.setOnEditorActionListener((v,a,event)->{if(a==android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH){offset[0]=0;refresh.run();return true;}return false;});
        list.setOnItemClickListener((parent,view,pos,id)->{if(pos<page.size())historyDetail(page.get(pos),holder[0]);});
        refresh.run();holder[0]=new AlertDialog.Builder(this).setTitle("Cała historia rozmów").setView(panel).setNeutralButton("Eksport TXT",(d,w)->exportHistory()).setNegativeButton("Zamknij",null).create();holder[0].show();
    }
    private void historyDetail(HistoryArchive.Entry entry,AlertDialog history){
        Store.Message m=entry.message;String ask=m.user?m.text:m.query;LinearLayout panel=dialogPanel();
        ScrollView scroll=new ScrollView(this);LinearLayout content=vert();TextView body=text(m.text,15,FG,false);body.setTextIsSelectable(true);content.addView(body);gap(content,8);
        for(Source s:m.sources){Button link=btn("Źródło: "+WebEngine.limit(s.title,65),false,()->openBrowser(s.url));content.addView(link,new LinearLayout.LayoutParams(-1,dp(43)));gap(content,5);}scroll.addView(content);panel.addView(scroll,new LinearLayout.LayoutParams(-1,dp(300)));
        AlertDialog.Builder d=new AlertDialog.Builder(this).setTitle(m.user?"Twoje pytanie":"Zapisana odpowiedź").setView(panel).setNeutralButton("Kopiuj",(v,w)->copy(m.text)).setNegativeButton("Wróć",null);
        if(ask!=null&&!ask.trim().isEmpty())d.setPositiveButton("Zapytaj ponownie",(v,w)->{if(history!=null)history.dismiss();input.setText(ask);input.setSelection(input.length());});d.show();
    }
    private static final int EXPORT_HISTORY=1707;
    private void exportHistory(){Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("text/plain").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,"Chatek_historia.txt");try{startActivityForResult(intent,EXPORT_HISTORY);}catch(Exception e){Toast.makeText(this,"Brak programu do zapisu pliku.",Toast.LENGTH_SHORT).show();}}
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){
        super.onActivityResult(requestCode,resultCode,data);if(requestCode!=EXPORT_HISTORY||resultCode!=RESULT_OK||data==null||data.getData()==null)return;
        Uri uri=data.getData();work.submit(()->{try(java.io.OutputStream out=getContentResolver().openOutputStream(uri)){if(out==null)throw new java.io.IOException("Brak dostępu do pliku");store.archive.exportText(out);runOnUiThread(()->Toast.makeText(this,"Wyeksportowano całe archiwum.",Toast.LENGTH_SHORT).show());}catch(Exception e){runOnUiThread(()->Toast.makeText(this,"Nie udało się zapisać historii.",Toast.LENGTH_SHORT).show());}});
    }
    private void showSaved(){List<Source> saved=new ArrayList<>(store.saved.values());if(saved.isEmpty()){new AlertDialog.Builder(this).setTitle("Zapisane strony").setMessage("Kliknij Zapisz przy dowolnym źródle.").setPositiveButton("OK",null).show();return;}String[] labels=new String[saved.size()];for(int i=0;i<saved.size();i++)labels[i]=saved.get(i).title;new AlertDialog.Builder(this).setTitle("Zapisane strony").setItems(labels,(d,i)->{Source s=saved.get(i);if(!s.content.trim().isEmpty()||!s.snippet.trim().isEmpty()){String excerpt=s.content.isEmpty()?s.snippet:WebEngine.bestPassages(s.content,"",8,2500);new AlertDialog.Builder(this).setTitle(s.title).setMessage(excerpt+"\n\n"+s.url).setPositiveButton("Otwórz w sieci",(a,b)->openBrowser(s.url)).setNeutralButton("Usuń",(a,b)->{store.unbookmark(s.url);render(false);}).setNegativeButton("Zamknij",null).show();}else openBrowser(s.url);}).setNegativeButton("Zamknij",null).show();}
    private boolean connected(){ConnectivityManager manager=(ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);Network n=manager.getActiveNetwork();NetworkCapabilities c=n==null?null:manager.getNetworkCapabilities(n);return c!=null&&c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);}
    private void submit(String raw){if(busy){Toast.makeText(this,"Poczekaj na zakończenie wyszukiwania.",Toast.LENGTH_SHORT).show();return;}String q=raw.trim();if(q.isEmpty())return;
        if(BackgroundAssistantService.active()&&!voiceQuestion){
            WakePhrase.Match addressed=WakePhrase.parse(q,prefs().getString("wakeName","Chatek"),prefs().getString("wakeAliases",""));
            String command=addressed.found&&!addressed.question.isEmpty()?addressed.question:q;
            if(HistoryIndex.normalize(command).equals("lokalizacja gps")){input.setText("");gpsDialog();return;}
            if(HistoryIndex.normalize(command).equals("czulosc mikrofonu")){input.setText("");quickMicDialog();return;}
            if(HistoryIndex.normalize(command).equals("imie asystenta")||HistoryIndex.normalize(command).equals("ustawienia")){input.setText("");settingsDialog();return;}
            if(BackgroundAnswerEngine.requiresUi(command))stopBackgroundForUi();
            else {if(BackgroundAssistantService.askFromUi(q)){input.setText("");((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(input.getWindowToken(),0);refreshBackgroundUi();}else Toast.makeText(this,"Asystent w tle jest zajęty lub się uruchamia.",Toast.LENGTH_SHORT).show();return;}
        }
        if(!voiceQuestion){WakePhrase.Match call=WakePhrase.parse(q,prefs().getString("wakeName","Chatek"),prefs().getString("wakeAliases",""));if(call.found&&!call.question.isEmpty())q=call.question;}String history=HistoryIndex.command(q);if(history!=null){input.setText("");stopVoice();historyDialog(history);return;}replyCycle++;speaker.stop();stopRadio();if(voice!=null&&voice.running()){voice.interruptOnly(false);voice.pause();}q=WebEngine.limit(q,1500);input.setText("");((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(input.getWindowToken(),0);store.add(new Store.Message(true,q,"",Collections.emptyList()));render(true);
        FollowUpCommand.Request more=FollowUpCommand.parse(q);
        if(more!=null){
            Store.Message last=store.lastAnswer();
            if(last==null){answer("Najpierw zadaj pytanie, które chcesz rozwinąć.",q,Collections.emptyList());return;}
            if(last.sources.isEmpty()){
                if(!more.topic.isEmpty()){if(offline||!connected())offlineSearch(more.topic);else search(more.topic);}
                else answer("Nie mam dodatkowych źródeł do tej odpowiedzi. Zapytaj o konkretny szczegół.",last.query,Collections.emptyList());return;
            }
            expandAnswer(last,more.topic,more.position);return;
        }
        if(HistoryIndex.normalize(q).equals("lokalizacja gps")){voiceQuestion=false;resumeVoice();gpsDialog();return;}
        String scheduled=ScheduleManager.command(this,q);if(scheduled!=null){answer(scheduled,q,Collections.emptyList());return;}
        MapsTools.Request mapRequest=MapsTools.parse(q);if(mapRequest!=null){final boolean net=!offline&&connected();executeTask(q,()->MapsTools.answer(getApplicationContext(),mapRequest,net,foreground));return;}
        DiscoveryTools.Request discovery=DiscoveryTools.parse(q);if(discovery!=null){final boolean net=!offline&&connected();executeTask(q,()->DiscoveryTools.answer(getApplicationContext(),prefs(),discovery,net,foreground));return;}
        String local=PersonalAssistant.local(q,prefs());if(local!=null){answer(local,q,Collections.emptyList());return;}
        if(HistoryResearch.historical(q)&&!AssistantMath.explicitCalculation(q)&&!AssistantInfo.isNews(q)&&!AssistantInfo.isWeather(q)&&WebEngine.findUrl(q)==null&&pinnedSite.isEmpty()){
            if(offline||!connected())offlineSearch(q);else search(q);return;
        }
        if(routeTool(q))return;
        Matcher m=SOURCE_COMMAND.matcher(q);if(m.matches()){List<Source> list=store.lastSources();try{int n=Integer.parseInt(m.group(1));if(n<1||n>list.size())throw new Exception();readSource(list.get(n-1),m.group(2)==null?store.lastQuery():m.group(2));}catch(Exception ex){answer("Nie ma takiego źródła w ostatnich wynikach.","",Collections.emptyList());}return;}
        String url=WebEngine.findUrl(q);String query=WebEngine.cleanQuery(q);if(url!=null){String filter=WebEngine.URL.matcher(q).replaceAll("").replaceFirst("(?iu)^(przeczytaj|otwórz|sprawdź|podsumuj|znajdź na stronie)\\s*","").trim();if(q.equals(url)||("https://"+q).equals(url))filter="";pin(url);siteQuestion(url,filter);return;}
        if(!pinnedSite.isEmpty()&&!QuestionAnswer.normalize(q).matches(".*\\b(w internecie|w sieci|online)\\b.*")){siteQuestion(pinnedSite,query);return;}
        if(offline||!connected()){offlineSearch(q);return;}search(q);}
    private interface InfoTask{AssistantInfo.Reply run()throws Exception;}
    private void executeTask(String q,InfoTask task){long id=++requestId;setBusy(true,"Pobieram informacje…");pending=work.submit(()->{try{AssistantInfo.Reply r=task.run();runOnUiThread(()->finish(id,new QuestionAnswer.Result(r.text,r.spoken),q,r.sources));}catch(Exception e){runOnUiThread(()->finish(id,new QuestionAnswer.Result("Nie udało się pobrać informacji. Sprawdź połączenie lub ustawienia źródła.","Nie udało się pobrać informacji."),q,Collections.emptyList()));}});}
    private boolean routeTool(String q){if(WebEngine.findUrl(q)!=null)return false;String k=AssistantInfo.n(q);
        if(pinnedSite.isEmpty()&&!EnglishWiki.explicit(q)){AssistantInfo.Reply record=RecordFacts.answer(q);if(record!=null){respond(new QuestionAnswer.Result(record.text,record.spoken),q,record.sources);return true;}}
        DailyEntertainment.HoroscopeRequest horoscope=DailyEntertainment.horoscopeRequest(q);
        if(horoscope!=null){AssistantInfo.Reply r=DailyEntertainment.horoscope(horoscope,java.time.LocalDate.now());respond(new QuestionAnswer.Result(r.text,r.spoken),q,r.sources);return true;}
        int coin=DailyEntertainment.coinCount(q);if(coin>0){answer(DailyEntertainment.toss(coin),q,Collections.emptyList());return true;}
        if(DailyEntertainment.dailyFact(q)){
            boolean online=!offline&&connected();java.time.LocalDate date=java.time.LocalDate.now();
            executeTask(q,()->DailyFact.daily(date,online,prefs(),DailyFact::web));return true;
        }
        if(k.matches("^(kalkulator|przelicznik|przelicznik miar)$")){voiceQuestion=false;resumeVoice();if(k.equals("kalkulator"))calculator();else converter();return true;}
        if(k.matches("^(ktora godzina|jaki dzis dzien|jaka jest data|jaka data|dzisiejsza data|ktora jest godzina)$")){answer(new java.text.SimpleDateFormat("EEEE, d MMMM yyyy, HH:mm",new Locale("pl","PL")).format(new Date()),q,Collections.emptyList());return true;}
        if(k.matches("^(ustawienia|imie asystenta|czulosc mikrofonu|diagnostyka|sprawdz mikrofon|test mikrofonu)$")){voiceQuestion=false;if(k.equals("ustawienia")||k.equals("imie asystenta"))settingsDialog();else if(k.equals("czulosc mikrofonu"))quickMicDialog();else if(k.equals("diagnostyka")){resumeVoice();diagnostics();}else micTest();return true;}
        if(k.matches("^(radio|wlacz radio|pusc radio)$")){voiceQuestion=false;resumeVoice();radioDialog();return true;}
        if(k.matches("^(stop|ucisz|przestan|zatrzymaj radio|zakoncz rozmowe)$")){replyCycle++;speaker.stop();stopRadio();voiceQuestion=false;if(k.equals("zakoncz rozmowe"))stopVoice();else resumeVoice();return true;}
        Store.Message prev=store.lastAnswerWithSources();
        if(k.matches("^(przeczytaj zapisana tresc|czytaj zapisana tresc|przeczytaj wiecej|czytaj wiecej)$")&&prev!=null&&!prev.sources.isEmpty()&&WikiKnowledge.isKnowledge(prev.sources.get(0))){
            Source src=prev.sources.get(0);String full=WebEngine.limit(src.content,15000);if(full.isEmpty())full=src.snippet;
            respond(new QuestionAnswer.Result(full,SpeechText.spoken(full)),prev.query,prev.sources);return true;}
        int more=AssistantInfo.moreIndex(q);
        if(more>=0){if(prev==null){answer("Najpierw zadaj pytanie.",q,Collections.emptyList());return true;}expandAnswer(prev,"",more);return true;}
        if(k.matches("^(wiecej|wiecej informacji|rozwin|rozwin odpowiedz|opowiedz wiecej|powiedz wiecej|podaj szczegoly|szczegoly)$")){
            if(prev==null)answer("Najpierw zadaj pytanie, które chcesz rozwinąć.",q,Collections.emptyList());else expandAnswer(prev,"",-1);return true;}
        if(k.startsWith("wiecej o ")||k.startsWith("opowiedz wiecej o ")||k.startsWith("powiedz wiecej o ")){
            String topic=q.replaceFirst("(?iu)^(?:(?:opowiedz|powiedz)\\s+)?wi[ęe]cej\\s+o\\s+","").replaceAll("[?!.]+$","").trim();
            if(prev!=null&&TravelGuide.guideSources(prev.sources)){expandAnswer(prev,topic,-1);return true;}
            if(!topic.isEmpty()){if(offline||!connected())offlineSearch(topic);else search(topic);return true;}
        }
        String travel=TravelGuide.destination(q,prefs().getString("city","Łódź"));
        if(travel!=null&&pinnedSite.isEmpty()){if(TravelGuide.isLocal(travel)) {AssistantInfo.Reply r=TravelGuide.list(TravelGuide.lodz());respond(new QuestionAnswer.Result(r.text,r.spoken),q,r.sources);}
            else {boolean net=!offline&&connected();executeTask(q,()->TravelGuide.guide(travel,net));}return true;}
        if(k.matches("^(dalej|nastepne|wiecej wiadomosci)$")){if(newsItems.isEmpty()){answer("Najpierw poproś o wiadomości.",q,Collections.emptyList());return true;}newsOffset+=5;AssistantInfo.Reply r=AssistantInfo.headlines(newsItems,newsOffset);respond(new QuestionAnswer.Result(r.text,r.spoken),lastNewsQuery,r.sources);return true;}
        boolean isNews=AssistantInfo.isNews(q),isWeather=AssistantInfo.isWeather(q),isEvents=AssistantInfo.isEvents(q);if(!(isNews||isWeather||isEvents))return false;
        if(offline||!connected()){offlineSearch(q);return true;}
        String city=AssistantInfo.city(q,prefs().getString("city","Łódź"));if(isWeather){executeTask(q,()->AssistantInfo.weather(city,q));return true;}if(isEvents){String key=prefs().getString("tmKey","");executeTask(q,()->AssistantInfo.events(city,key));return true;}
        long id=++requestId;setBusy(true,"Pobieram najnowsze nagłówki…");String provider=prefs().getString("newsProvider","Google News");pending=work.submit(()->{try{List<Source> found=AssistantInfo.news(q,provider);AssistantInfo.Reply r=AssistantInfo.headlines(found,0);runOnUiThread(()->{if(destroyed||id!=requestId)return;newsItems=found;newsOffset=0;lastNewsQuery=q;finish(id,new QuestionAnswer.Result(r.text,r.spoken),q,r.sources);});}catch(Exception e){runOnUiThread(()->finish(id,new QuestionAnswer.Result("Nie udało się pobrać wiadomości z RSS.","Nie udało się pobrać wiadomości."),q,Collections.emptyList()));}});return true;}
    private void expandAnswer(Store.Message msg,String topic,int position){
        stopBackgroundForUi();if(busy){Toast.makeText(this,"Trwa wyszukiwanie.",Toast.LENGTH_SHORT).show();return;}
        List<Source> srcs=msg.sources;boolean noNet=offline||!connected();boolean guide=TravelGuide.guideSources(srcs);
        if(srcs.isEmpty()||position>=srcs.size()){answer("Nie mam takiej dodatkowej informacji.",msg.query,srcs);return;}
        if(position>=0){Source src=srcs.get(position);if(guide||noNet||EnglishWiki.isTranslated(src)){answer(src.title+"\n"+(src.content.isEmpty()?src.snippet:src.content),msg.query,Collections.singletonList(src));return;}
            if(src.provider.equals("Google News")){search(src.title);return;}readUrl(src.url,"");return;}
        // News pagination is a real continuation rather than a second reading of the same headline.
        if(topic.isEmpty()&&!newsItems.isEmpty()&&msg.query.equals(lastNewsQuery)&&(srcs.get(0).provider.equals("Google News")||srcs.get(0).provider.equals("Polsat News"))){
            newsOffset+=5;AssistantInfo.Reply r=AssistantInfo.headlines(newsItems,newsOffset);respond(new QuestionAnswer.Result(r.text,r.spoken),msg.query,r.sources);return;
        }
        List<String> prior=store.priorAnswers(msg);
        String query=msg.query.isEmpty()?srcs.get(0).title:msg.query;
        AssistantInfo.Reply extra=FollowUpEngine.more(srcs,query,topic,prior,noNet);
        if(extra!=null){respond(new QuestionAnswer.Result(extra.text,extra.spoken),query,extra.sources);return;}
        if(noNet){
            answer("Nie mam kolejnych informacji w zapisanych źródłach. Włącz Internet lub zapytaj o konkretny szczegół.",query,srcs);return;
        }
        String focus=topic.isEmpty()?query:topic;
        executeTask(query,()->{
            // Retrieve additional full text from a few relevant, not-yet-expanded Polish sources.
            List<Source> found=new ArrayList<>(srcs);List<Integer> indices=new ArrayList<>();List<Callable<Source>> jobs=new ArrayList<>();
            for(int i=0;i<found.size()&&jobs.size()<3;i++){
                Source src=found.get(i);
                if(src.url==null||!src.url.startsWith("https://")||src.content.length()>=7000||src.provider.startsWith("Prognoza")||src.provider.equals("Ticketmaster")||src.provider.equals("Google News")||src.provider.equals("Polsat News"))continue;
                if(!topic.isEmpty()&&QuestionAnswer.overlap(src.title+" "+src.snippet,QuestionAnswer.terms(topic))==0)continue;
                indices.add(i);jobs.add(()->{
                    if(WebEngine.hostKey(src.url).equals("en.wikipedia.org")){
                        if(!prefs().getBoolean("englishWiki",true))return src;
                        String translatedQuery=EnglishWiki.translate(focus,"pl","en");
                        Source raw=WebEngine.read(src.url,translatedQuery);
                        Source tr=EnglishWiki.localize(raw,translatedQuery,true,EnglishWiki::translate);
                        if(tr==null)return src;String combined=src.content+"\n\n"+tr.content;return new Source(src.title,src.url,tr.snippet,tr.provider,combined,tr.time);
                    }
                    Source page=WebEngine.read(src.url,focus);
                    if(page.content.length()<=src.content.length())return src;
                    return new Source(src.title,page.url,page.snippet,"Treść strony • "+src.provider,page.content,page.time);
                });
            }
            if(!jobs.isEmpty()){
                ExecutorService pool=Executors.newFixedThreadPool(jobs.size());
                try{List<Future<Source>> result=pool.invokeAll(jobs,18,TimeUnit.SECONDS);for(int i=0;i<result.size();i++)try{Source s=result.get(i).get();if(s!=null)found.set(indices.get(i),s);}catch(Exception ignored){}}
                finally{pool.shutdownNow();}
            }
            AssistantInfo.Reply more=FollowUpEngine.more(found,query,topic,prior,false);if(more!=null)return more;
            if(!topic.isEmpty()){
                List<Source> extraSources=WebEngine.enrichWide(WebEngine.searchWide(topic+" "+query,topic),topic,3);
                found.addAll(extraSources);more=FollowUpEngine.more(found,query,topic,prior,false);if(more!=null)return more;
            }
            String text="Nie znalazłem kolejnych pasujących informacji w odczytanych źródłach. Możesz zapytać o konkretny szczegół.";
            return new AssistantInfo.Reply(text,text,found);
        });
    }
    private void siteQuestion(String url,String query){if(offline||!connected()){List<Source> cached=new ArrayList<>();String host=WebEngine.hostKey(url);for(Source s:store.allCached())if(WebEngine.hostKey(s.url).equals(host)&&cached.size()<12)cached.add(s);if(cached.isEmpty()){answer("Nie mam zapisanej treści tej witryny. Włącz Internet, aby ją odczytać.",query,Collections.emptyList());return;}respond(QuestionAnswer.answer(cached,query,true,true),query,cached);return;}readUrl(url,query);}
    private void offlineSearch(String q){Store.Message previous=store.lastAnswerWithSources();WikiKnowledge.Request req=WikiKnowledge.request(q,previous==null?"":WikiKnowledge.context(previous.sources));AssistantInfo.Reply stored=WikiKnowledge.cached(req,store.cachedForQuery(q));if(stored!=null){respond(new QuestionAnswer.Result("Zapisane dane (mogą być nieaktualne):\n"+stored.text,stored.spoken),q,stored.sources);return;}List<Source> hits=WebEngine.rankSaved(store.cachedForQuery(q),q);if(hits.isEmpty()){answer("Nie znalazłem pasujących informacji w historii i zapisanych stronach. Aby pobrać nowe źródła, włącz internet i tryb Internet.",q,Collections.emptyList());return;}if(req!=null&&WikiKnowledge.exactFact(req.kind)){QuestionAnswer.Result r=WikiKnowledge.exactFallback(req,hits,q);respond(new QuestionAnswer.Result("Zapisane dane (mogą być nieaktualne):\n"+r.text,r.spoken),q,hits);}else respond(QuestionAnswer.answer(hits,q,false,true),q,hits);}
    private List<Source> awaitEnglish(Future<List<Source>> future,long deadline){
        if(future==null)return Collections.emptyList();
        try{return future.get(Math.max(100,deadline-SystemClock.elapsedRealtime()),TimeUnit.MILLISECONDS);}
        catch(InterruptedException e){Thread.currentThread().interrupt();return Collections.emptyList();}
        catch(Exception e){future.cancel(true);return Collections.emptyList();}
    }
    private void search(String q){
        long id=++requestId;setBusy(true,"Szukam w źródłach i tłumaczę…");
        Store.Message previous=store.lastAnswerWithSources();String context=previous==null?"":WikiKnowledge.context(previous.sources);
        final boolean explicitEnglish=EnglishWiki.explicit(q);
        final boolean englishEnabled=explicitEnglish||prefs().getBoolean("englishWiki",true);
        final String actual=explicitEnglish?EnglishWiki.clean(q):q;
        final WikiKnowledge.Request request=WikiKnowledge.request(actual,context);
        if(actual.trim().isEmpty()){setBusy(false,"");answer("Podaj hasło, które mam wyszukać w angielskiej Wikipedii.",q,Collections.emptyList());return;}
        pending=work.submit(()->{
            ExecutorService englishPool=englishEnabled?Executors.newSingleThreadExecutor():null;
            final long deadline=SystemClock.elapsedRealtime()+28000;
            final Future<List<Source>> englishFuture=englishPool==null?null:englishPool.submit(()->EnglishWiki.search(actual,HistoryResearch.broad(actual)||(request!=null&&WikiKnowledge.exactFact(request.kind))));
            try{
                if(explicitEnglish){
                    List<Source> en=awaitEnglish(englishFuture,deadline);
                    QuestionAnswer.Result result=EnglishWiki.hasTranslated(en)?WikiKnowledge.exactFallback(request,en,actual):new QuestionAnswer.Result("Nie udało się pobrać lub przetłumaczyć anglojęzycznego artykułu. Spróbuj ponownie albo sprawdź oryginalne źródło.","Nie udało się przetłumaczyć artykułu.");
                    if(!Thread.currentThread().isInterrupted())runOnUiThread(()->finish(id,result,q,en));return;
                }
                String[] pair=RecordFacts.split(actual);
                if(pair!=null&&RecordFacts.answer(actual)==null){
                    ExecutorService pairPool=Executors.newFixedThreadPool(2);
                    List<Source> big=new ArrayList<>(),small=new ArrayList<>();
                    try{
                        List<Callable<List<Source>>> jobs=Arrays.asList(
                            ()->WebEngine.enrichWide(WebEngine.searchWide(pair[0],String.join(" ",QuestionAnswer.terms(pair[0]))),pair[0],3),
                            ()->WebEngine.enrichWide(WebEngine.searchWide(pair[1],String.join(" ",QuestionAnswer.terms(pair[1]))),pair[1],3));
                        List<Future<List<Source>>> results=pairPool.invokeAll(jobs,32,TimeUnit.SECONDS);
                        try{big.addAll(results.get(0).get());}catch(Exception ignored){}
                        try{small.addAll(results.get(1).get());}catch(Exception ignored){}
                    }finally{pairPool.shutdownNow();}
                    if(Thread.currentThread().isInterrupted())return;
                    List<Source> en=awaitEnglish(englishFuture,deadline);
                    big.addAll(en);small.addAll(en);
                    String text="Największe: "+RecordFacts.evidence(big,pair[0],true)+"\n\nNajmniejsze: "+RecordFacts.evidence(small,pair[1],false);
                    List<Source> combined=new ArrayList<>(big);for(Source src:small)if(combined.stream().noneMatch(x->x.url.equals(src.url)))combined.add(src);
                    if(!Thread.currentThread().isInterrupted())runOnUiThread(()->finish(id,new QuestionAnswer.Result(text,SpeechText.spoken(text)),q,combined));return;
                }
                boolean historical=HistoryResearch.historical(actual)&&!AssistantInfo.isNews(actual)&&!AssistantInfo.isWeather(actual);
                AssistantInfo.Reply direct=null;
                if(request!=null&&!historical)try{direct=WikiKnowledge.search(request);}catch(Exception ignored){}
                if(Thread.currentThread().isInterrupted())return;
                // Structured Polish facts remain authoritative; translated articles are additional sources.
                if(direct!=null){
                    List<Source> combined=new ArrayList<>(direct.sources);combined.addAll(awaitEnglish(englishFuture,deadline));
                    AssistantInfo.Reply reply=direct;
                    if(!Thread.currentThread().isInterrupted())runOnUiThread(()->finish(id,new QuestionAnswer.Result(reply.text,reply.spoken),q,combined));return;
                }
                String cleaned=WebEngine.cleanQuery(actual);
                String query=historical?HistoryResearch.primary(actual):request==null?cleaned:(WikiKnowledge.exactFact(request.kind)?WikiKnowledge.label(request.kind)+" "+request.subject:request.subject);
                String alternate=historical?HistoryResearch.alternate(actual):String.join(" ",QuestionAnswer.terms(actual));
                List<Source> first=new ArrayList<>(WebEngine.searchWide(query,alternate));
                if(prefs().getBoolean("workerEnabled",false))try{first.addAll(WorkerSearch.search(prefs().getString("worker",""),prefs().getString("workerToken",""),query));}catch(Exception ignored){}
                if(Thread.currentThread().isInterrupted())return;
                first=WebEngine.rankWide(first,query,alternate,18);
                List<Source> en=awaitEnglish(englishFuture,deadline);
                if(Thread.currentThread().isInterrupted())return;
                if(historical&&(!first.isEmpty()||!en.isEmpty())){
                    List<Source> combined=new ArrayList<>(first);combined.addAll(en);
                    AssistantInfo.Reply reply=HistoryResearch.answer(actual,combined);
                    if(!Thread.currentThread().isInterrupted())runOnUiThread(()->finish(id,new QuestionAnswer.Result(reply.text,reply.spoken),q,reply.sources));return;
                }
                if(first.isEmpty()&&en.isEmpty()&&request!=null)try{
                    AssistantInfo.Reply reply=WikiKnowledge.search(request);
                    if(reply!=null){runOnUiThread(()->finish(id,new QuestionAnswer.Result(reply.text,reply.spoken),q,reply.sources));return;}
                }catch(Exception ignored){}
                List<Source> found=WebEngine.enrichWide(first,query,5);found.addAll(en);
                if(Thread.currentThread().isInterrupted())return;
                QuestionAnswer.Result result=found.isEmpty()?new QuestionAnswer.Result("Nie udało się pobrać wyników z Wikipedii ani wyszukiwarek. Spróbuj podać inne hasło lub adres strony.","Nie udało się pobrać wyników."):WikiKnowledge.exactFallback(request,found,actual);
                runOnUiThread(()->finish(id,result,q,found));
            }catch(Exception ex){
                if(!Thread.currentThread().isInterrupted())runOnUiThread(()->finish(id,new QuestionAnswer.Result("Nie udało się pobrać informacji. Spróbuj ponownie lub użyj innego zapytania.","Nie udało się pobrać informacji."),q,Collections.emptyList()));
            }finally{if(englishFuture!=null)englishFuture.cancel(true);if(englishPool!=null)englishPool.shutdownNow();}
        });
    }
    private void readSource(Source s,String q){stopBackgroundForUi();if(!busy&&EnglishWiki.isTranslated(s)){answer(s.title+"\n\n"+s.content,q,Collections.singletonList(s));return;}if(!busy&&s.provider.equals("Google News")&&!offline&&connected()){search(s.title);return;}if(busy){Toast.makeText(this,"Trwa wyszukiwanie.",Toast.LENGTH_SHORT).show();return;}pin(s.url);siteQuestion(s.url,q);}
    private void readUrl(String u,String q){long id=++requestId;setBusy(true,"Odczytuję stronę i pasujące podstrony…");pending=work.submit(()->{try{List<Source> pages=WebEngine.readSite(u,q);
            if(WebEngine.hostKey(u).equals("en.wikipedia.org")&&prefs().getBoolean("englishWiki",true)){
                String en=q.isEmpty()?"":EnglishWiki.translate(q,"pl","en");
                List<Source> localized=new ArrayList<>();for(Source raw:pages){try{Source tr=EnglishWiki.localize(raw,en,true,EnglishWiki::translate);if(tr!=null)localized.add(tr);}catch(Exception ignored){}}
                if(localized.isEmpty())throw new java.io.IOException("Brak dostępnego tłumaczenia angielskiego artykułu");pages=localized;
            }
            final List<Source> finalPages=pages;QuestionAnswer.Result result=QuestionAnswer.answer(finalPages,q,true,false);runOnUiThread(()->finish(id,result,q,finalPages));}catch(Exception e){String err="Nie udało się odczytać strony: "+e.getMessage()+". Spróbuj otworzyć ją w przeglądarce. Strony dynamiczne, chronione i z logowaniem nie zawsze są dostępne.";Source source=new Source("Adres strony",u,"","Bez pobranej treści");runOnUiThread(()->finish(id,new QuestionAnswer.Result(err,"Nie udało się odczytać tej strony."),q,Collections.singletonList(source)));}});}
    private void answer(String text,String q,List<Source> sources){respond(new QuestionAnswer.Result(text,text),q,sources);}
    private void respond(QuestionAnswer.Result result,String q,List<Source> sources){
        Store.Message msg=new Store.Message(false,SpeechText.display(result.text),q,sources);store.add(msg);render(true);
        boolean spokenQuestion=voiceQuestion;boolean aloud=autoRead.isChecked()&&(spokenQuestion||prefs().getBoolean("readTyped",false));voiceQuestion=false;
        if(spokenQuestion&&prefs().getBoolean("oneVoiceAnswer",false))stopVoice();
        boolean continuation=voice!=null&&voice.running()&&voice.continuous()&&!sources.isEmpty();
        if(aloud&&foreground){
            boolean offer=prefs().getBoolean("offerMoreVoice",true)&&!sources.isEmpty()&&FollowUpEngine.hasMore(sources,q,store.priorAnswers(msg));
            String speech=result.spoken;
            if(offer)speech+=". Mam więcej informacji. "+(continuation&&prefs().getBoolean("followUpVoice",true)?"Powiedz więcej.":"Zapytaj o więcej.");
            readAloud(speech,continuation);
        }else resumeVoice(continuation);
    }
    private void finish(long id,QuestionAnswer.Result result,String q,List<Source> sources){if(destroyed||id!=requestId)return;setBusy(false,"");respond(result,q,sources);}
    private void cancel(){requestId++;if(pending!=null)pending.cancel(true);voiceQuestion=false;setBusy(false,"Anulowano.");resumeVoice();}
    @Override protected void onDestroy(){destroyed=true;cancel();work.shutdownNow();stopVoice();if(speaker!=null)speaker.close();super.onDestroy();}
}

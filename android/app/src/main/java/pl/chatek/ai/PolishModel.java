package pl.chatek.ai;
import android.content.Context;
import java.io.*;
import java.net.*;
import java.util.zip.*;

final class PolishModel {
    static final String NAME="vosk-model-small-pl-0.22";
    interface Progress{void update(String message);}
    static File modelDir(Context c){return new File(new File(c.getFilesDir(),"vosk"),NAME);}
    static boolean ready(Context c){File d=modelDir(c);return new File(d,"am/final.mdl").isFile()&&new File(d,"conf/model.conf").isFile()&&new File(d,".ready").isFile();}
    static synchronized void prepare(Context c,Progress progress)throws Exception{
        if(ready(c))return;File destination=modelDir(c),base=destination.getParentFile();if(!base.mkdirs()&&!base.isDirectory())throw new IOException("Brak miejsca na model.");File zip=new File(base,NAME+".download"),temp=new File(base,NAME+".extract");delete(zip);delete(temp);HttpURLConnection conn=null;byte[] buf=new byte[65536];
        try{progress.update("Pobieranie polskiego modelu mowy (ok. 50 MB)…");conn=(HttpURLConnection)new URL("https://alphacephei.com/vosk/models/"+NAME+".zip").openConnection();conn.setConnectTimeout(20000);conn.setReadTimeout(30000);if(conn.getResponseCode()!=200)throw new IOException("Serwer modeli HTTP "+conn.getResponseCode());long total=conn.getContentLengthLong(),loaded=0;int last=-1;
            try(InputStream in=new BufferedInputStream(conn.getInputStream());OutputStream out=new BufferedOutputStream(new FileOutputStream(zip))){int n;while((n=in.read(buf))!=-1){if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Anulowano.");loaded+=n;if(loaded>150L*1024*1024)throw new IOException("Model przekracza limit rozmiaru.");out.write(buf,0,n);if(total>0){int pct=(int)(loaded*100/total);if(pct/5>last){last=pct/5;progress.update("Pobieranie modelu: "+pct+"%");}}}}
            if(total>0&&loaded!=total)throw new IOException("Pobieranie niekompletne.");progress.update("Rozpakowywanie polskiego modelu…");if(!temp.mkdirs())throw new IOException("Nie udało się utworzyć folderu.");long expanded=0;String root=temp.getCanonicalPath()+File.separator;
            try(ZipInputStream in=new ZipInputStream(new BufferedInputStream(new FileInputStream(zip)))){ZipEntry e;while((e=in.getNextEntry())!=null){File out=new File(temp,e.getName());if(!out.getCanonicalPath().startsWith(root))throw new IOException("Niebezpieczne archiwum.");if(e.isDirectory())out.mkdirs();else{out.getParentFile().mkdirs();try(OutputStream os=new BufferedOutputStream(new FileOutputStream(out))){int n;while((n=in.read(buf))!=-1){expanded+=n;if(expanded>500L*1024*1024)throw new IOException("Model przekracza limit rozpakowania.");os.write(buf,0,n);}}}in.closeEntry();}}
            File extracted=new File(temp,NAME);if(!new File(extracted,"am/final.mdl").isFile()||!new File(extracted,"conf/model.conf").isFile())throw new IOException("Nieprawidłowy model.");new File(extracted,".ready").createNewFile();delete(destination);if(!extracted.renameTo(destination))throw new IOException("Nie udało się zapisać modelu.");progress.update("Model mowy gotowy. Nasłuch działa offline.");
        }finally{if(conn!=null)conn.disconnect();delete(zip);delete(temp);}
    }
    private static void delete(File f){if(f.isDirectory()){File[] list=f.listFiles();if(list!=null)for(File c:list)delete(c);}if(f.exists())f.delete();}
}

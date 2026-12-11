package com.zkaria.tv;

import android.content.Context;
import android.content.Intent;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Persistent diagnostics for server failures; stream URLs and cookies are deliberately omitted. */
public final class PlaybackLog {
    private static final String FILE_NAME = "server_failures.jsonl";
    private PlaybackLog() {}

    public static synchronized void record(Context context, String server, String media, String stage, String error) {
        try {
            JSONObject row=new JSONObject();
            row.put("time",new SimpleDateFormat("yyyy-MM-dd HH:mm:ss",Locale.US).format(new Date()));
            row.put("server",safe(server)); row.put("media",safe(media));
            row.put("stage",safe(stage)); row.put("error",safe(error));
            File file=new File(context.getFilesDir(),FILE_NAME);
            try(FileWriter writer=new FileWriter(file,true)){writer.write(row.toString());writer.write("\n");}
        } catch(Exception e) { android.util.Log.e("ZAKARIA-TV","Could not save server failure log",e); }
    }

    public static synchronized String readReport(Context context) {
        File file=new File(context.getFilesDir(),FILE_NAME);
        if(!file.exists()) return "لا توجد إخفاقات مسجلة حتى الآن.";
        StringBuilder out=new StringBuilder("ZAKARIA TV — تقرير السيرفرات الفاشلة\n\n");
        try(BufferedReader reader=new BufferedReader(new FileReader(file))){
            String line; int count=0;
            while((line=reader.readLine())!=null){
                try {
                    JSONObject row=new JSONObject(line); count++;
                    out.append(count).append(") ").append(row.optString("server")).append("\n")
                       .append("المحتوى: ").append(row.optString("media")).append("\n")
                       .append("المرحلة: ").append(row.optString("stage")).append("\n")
                       .append("الوقت: ").append(row.optString("time")).append("\n")
                       .append("الخطأ: ").append(row.optString("error")).append("\n\n");
                } catch(Exception ignored) {}
            }
            if(count==0) return "لا توجد إخفاقات مسجلة حتى الآن.";
            out.append("عدد الإخفاقات المسجلة: ").append(count);
        } catch(Exception e) { return "تعذر قراءة التقرير: "+e.getMessage(); }
        return out.toString();
    }

    public static void shareReport(Context context) {
        Intent send=new Intent(Intent.ACTION_SEND); send.setType("text/plain");
        send.putExtra(Intent.EXTRA_SUBJECT,"ZAKARIA TV — Server Diagnostics");
        send.putExtra(Intent.EXTRA_TEXT,readReport(context));
        context.startActivity(Intent.createChooser(send,"تصدير تقرير السيرفرات"));
    }

    public static synchronized void clear(Context context) {
        File file=new File(context.getFilesDir(),FILE_NAME); if(file.exists()) file.delete();
    }
    private static String safe(String value){return value==null?"":value;}
}

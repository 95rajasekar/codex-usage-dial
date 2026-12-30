package dev.usagedial;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.Bundle;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.Calendar;

public class Main extends Activity {
    static final int WHITE=0xfff0f4fb,SOFT=0xffadb9cc,MINT=0xff6debd0,DARK=0xff0e141c,FIELD=0xff202631;
    LinearLayout body;
    FrameLayout preview;
    SharedPreferences pref;
    EditText pair;
    TextView message;
    Button connect;
    boolean busy=false;
    int dp(int i){return Math.round(getResources().getDisplayMetrics().density*i);}
    GradientDrawable bg(int color,int round){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(round));return d;
    }
    void add(LinearLayout host,View v,int h,int top){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,h<0?-2:dp(h));lp.topMargin=dp(top);host.addView(v,lp);
    }
    TextView text(String s,int size,int color,int top){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setLineSpacing(0,1.11f);
        if(size>=19)t.setTypeface(Typeface.create("sans-serif-medium",0));
        add(body,t,-1,top);return t;
    }
    Button button(String s,boolean bright,View.OnClickListener action){
        Button b=new Button(this);b.setAllCaps(false);b.setText(s);b.setTextSize(15);
        b.setTextColor(bright?DARK:WHITE);b.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x35ffffff),bg(bright?MINT:FIELD,18),null));
        b.setOnClickListener(action);add(body,b,52,12);return b;
    }
    EditText field(String hint,int input){
        EditText e=new EditText(this);e.setTextColor(WHITE);e.setHintTextColor(SOFT);e.setTextSize(16);e.setHint(hint);e.setInputType(input);
        e.setSingleLine(true);e.setBackground(bg(FIELD,15));e.setPadding(dp(14),0,dp(14),0);e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        e.setSaveEnabled(false);add(body,e,52,10);return e;
    }
    void redraw(){
        if(preview==null)return;
        preview.removeAllViews();
        View v=Dial.views(this).apply(this,preview);
        v.setOnClickListener(null);v.findViewById(R.id.toggle).setOnClickListener(x->{Dial.flip(this);redraw();});
        preview.addView(v,new FrameLayout.LayoutParams(-1,-1));
    }
    void sync(String code,boolean first){
        if(busy)return;
        try{new Link(code);}catch(Exception e){message.setText("Paste the complete private UD1 code from your computer.");return;}
        busy=true;connect.setEnabled(false);message.setText("Checking your computer…");
        SyncJob.sync(this,code,first,()->{
            busy=false;
            if(isDestroyed()||isFinishing())return;
            if(first&&pref.contains("code")){build();return;}
            connect.setEnabled(true);redraw();
            message.setText(pref.getString("problem","Updated just now. Your widget has the latest reading."));
        });
    }
    void pin(){
        AppWidgetManager wm=AppWidgetManager.getInstance(this);
        if(wm.isRequestPinAppWidgetSupported()&&wm.requestPinAppWidget(new ComponentName(this,Dial.class),null,null))return;
        new AlertDialog.Builder(this).setTitle("Add Usage Dial").setMessage("Long-press an empty area on your Home screen. Choose Widgets, search for Usage Dial and tap Add.").setPositiveButton("OK",null).show();
    }
    void build(){
        body.removeAllViews();pair=null;
        text("USAGE DIAL",12,MINT,4).setLetterSpacing(.16f);
        text("ChatGPT & Codex",26,WHITE,4);
        preview=new FrameLayout(this);add(body,preview,228,16);redraw();
        boolean paired=pref.contains("code");
        if(paired||pref.contains("at"))button("Add to Home screen",true,v->pin());
        if(!paired){
            text("Connect your computer",20,WHITE,19);
            text("Run the Usage Dial helper on Windows or macOS. On the same Wi-Fi, scan its QR code with Camera or Lens, copy the text and paste it here.",14,SOFT,6);
            pair=field("Private pairing code",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        }
        connect=button(paired?"Sync now":"Connect",!paired,v->sync(paired?pref.getString("code",""):pair.getText().toString().trim(),!paired));
        connect.setEnabled(!busy);
        message=text(pref.getString("problem",paired?"Automatic sync is on. Android may delay the 15-minute checks.":""),13,0xffffce96,8);
        message.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        if(!paired){
            if(!pref.contains("at"))button("Add to Home screen",false,v->pin());
            button("Enter limits manually",false,v->{if(!busy)manual();});
        }else{
            text("Keep the computer awake and the helper running on the same network. Tap the widget to sync. Tap Left or Used to switch views.",14,SOFT,9);
            button("Disconnect and clear readings",false,v->new AlertDialog.Builder(this).setTitle("Disconnect computer?").setMessage("This removes pairing and readings from this phone.").setPositiveButton("Disconnect",(d,w)->{
                pref.edit().clear().putLong("generation",pref.getLong("generation",0)+1).apply();
                SyncJob.schedule(this);Dial.update(this);build();
            }).setNegativeButton("Cancel",null).show());
        }
        text("Uses the Codex allowance. This matches ChatGPT on accounts with shared limits. Check Settings → Usage in ChatGPT to confirm.",13,SOFT,16);
        text("Independent widget  ·  No ChatGPT password needed",12,SOFT,12);
    }
    void manual(){
        body.removeAllViews();preview=null;
        text("Manual readings",24,WHITE,8);
        text("Enter the percentages left from ChatGPT → Settings → Usage. Reset times are optional. Connect a computer to automate this.",14,SOFT,10);
        final EditText[] fields=new EditText[2];
        final long[] dates=new long[2];
        for(int i=0;i<2;i++){
            final int j=i;
            text(i==0?"5-hour limit":"Weekly limit",18,Dial.colors[i],18);
            fields[i]=field("Remaining %",InputType.TYPE_CLASS_NUMBER);
            int val=pref.getInt("p"+i,-1);long t=pref.getLong("t"+i,0);
            if(val>=0&&(t==0||t>System.currentTimeMillis())){fields[i].setText(""+val);dates[i]=t;}
            Button date=button(dates[i]>0?Dial.fmt(t,"EEE d MMM · HH:mm"):"Set reset time",false,v->{
                Calendar cal=Calendar.getInstance();cal.setTimeInMillis(dates[j]>0?dates[j]:System.currentTimeMillis()+3600000);
                DatePickerDialog picker=new DatePickerDialog(this,(d,y,m,day)->{
                    cal.set(y,m,day);
                    new TimePickerDialog(this,(a,h,min)->{
                        cal.set(Calendar.HOUR_OF_DAY,h);cal.set(Calendar.MINUTE,min);cal.set(Calendar.SECOND,0);cal.set(Calendar.MILLISECOND,0);
                        dates[j]=cal.getTimeInMillis();((Button)v).setText(Dial.fmt(dates[j],"EEE d MMM · HH:mm"));
                    },cal.get(Calendar.HOUR_OF_DAY),cal.get(Calendar.MINUTE),true).show();
                },cal.get(Calendar.YEAR),cal.get(Calendar.MONTH),cal.get(Calendar.DAY_OF_MONTH));
                picker.getDatePicker().setMinDate(System.currentTimeMillis());picker.show();
            });
            date.setOnLongClickListener(v->{dates[j]=0;date.setText("Set reset time");return true;});
        }
        text("Hold a reset time to clear it.",12,SOFT,8);
        button("Save readings",true,v->{
            SharedPreferences.Editor e=pref.edit();
            for(int i=0;i<2;i++){
                String s=fields[i].getText().toString();
                if(!s.matches("[0-9]{1,3}")||Integer.parseInt(s)>100){fields[i].setError("Enter 0 to 100");return;}
                if(dates[i]!=0&&dates[i]<=System.currentTimeMillis()){Toast.makeText(this,"Choose a future reset time",Toast.LENGTH_LONG).show();return;}
                e.putInt("p"+i,Integer.parseInt(s)).putLong("t"+i,dates[i]);
            }
            e.putLong("at",System.currentTimeMillis()).putLong("generation",pref.getLong("generation",0)+1).remove("problem").remove("code").apply();
            SyncJob.schedule(this);Dial.update(this);build();
        });button("Cancel",false,v->build());
    }
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);pref=SyncJob.prefs(this);
        ScrollView screen=new ScrollView(this);screen.setFillViewport(true);
        screen.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
        body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(20),dp(18),dp(20),dp(28));
        screen.addView(body);setContentView(screen);build();SyncJob.schedule(this);
    }
    @Override protected void onResume(){
        super.onResume();redraw();
        if(preview!=null&&pref.contains("code")&&!busy&&System.currentTimeMillis()-pref.getLong("at",0)>20000)sync(pref.getString("code",""),false);
    }
}

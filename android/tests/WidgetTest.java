package dev.usagedial;
import android.content.*;
import android.view.*;
import android.widget.*;
import android.graphics.*;
import android.app.job.JobScheduler;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import java.io.*;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="w400dp-h840dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class WidgetTest {
    @Test public void nativeWidget() throws Exception{
        Main a=Robolectric.buildActivity(Main.class).setup().get();
        assertNotNull(a.pair);
        SharedPreferences p=SyncJob.prefs(a);
        long now=System.currentTimeMillis();
        SharedPreferences.Editor edit=p.edit();
        String body="{\"at\":"+now+",\"windows\":{\"300\":{\"left\":72,\"reset\":"+(now/1000+8040)+"},\"10080\":{\"left\":38,\"reset\":"+(now/1000+288000)+"}}}";
        assertNull(SyncJob.store(body,edit));
        edit.putString("code","mock").commit();
        SyncJob.schedule(a);
        assertNotNull(a.getSystemService(JobScheduler.class).getPendingJob(SyncJob.ID));
        a.build();
        View v=a.preview.getChildAt(0);
        assertEquals("72 percent left",v.findViewById(R.id.dial0).getContentDescription());
        assertEquals(View.VISIBLE,v.findViewById(R.id.time0).getVisibility());
        assertEquals(View.VISIBLE,v.findViewById(R.id.date1).getVisibility());
        int width=680,height=448;
        v.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY));
        v.layout(0,0,width,height);
        TextView footer=v.findViewById(R.id.status);assertTrue(footer.getText().toString().contains("Synced"));assertTrue(footer.getHeight()>0);
        Bitmap b=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);v.draw(new Canvas(b));
        try(FileOutputStream f=new FileOutputStream(File.createTempFile("widget-preview-", ".png"))){b.compress(Bitmap.CompressFormat.PNG,100,f);}
        v.findViewById(R.id.toggle).performClick();
        assertEquals("28 percent used",a.preview.findViewById(R.id.dial0).getContentDescription());
        p.edit().putLong("t0",now-1000).commit();a.redraw();
        assertEquals("No current reading",a.preview.findViewById(R.id.dial0).getContentDescription());
        assertEquals("62 percent used",a.preview.findViewById(R.id.dial1).getContentDescription());
        a.manual();
    }
}

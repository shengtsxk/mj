import inkrealm.net.NetClient;
import com.badlogic.gdx.utils.Array;
import java.util.Base64;

public class NetPeer {
    public static void main(String[] a) throws Exception {
        String user=a[0], pass=a[1], host=a.length>2?a[2]:"127.0.0.1"; int port=a.length>3?Integer.parseInt(a[3]):25570;
        NetClient c=NetClient.connect(host,port,4000);
        c.auth(user,pass,"1.0.0");
        NetClient.AuthResult r=c.awaitAuth(7000);
        System.out.println("auth ok="+r.ok+" msg="+r.message+" seed="+c.seed);
        if(!r.ok) System.exit(2);
        Thread.sleep(900);
        c.drainJoined();
        c.sendChat("道友，山水相逢，同游此卷。");
        if(a.length>4 && a[4].contains("friend")) c.friendReq(a[5]);
        long t0=System.currentTimeMillis();
        byte[] pcm=new byte[1280];
        int lastMsg=0;
        System.out.println("peer running");
        while(System.currentTimeMillis()-t0<45000){
            double t=(System.currentTimeMillis()-t0)/1000.0;
            float x=-2.4f+(float)(Math.sin(t*1.4)*0.35), z=-0.4f+(float)(Math.cos(t*1.4)*0.35);
            c.sendMove(x,43.3f,z,(float)(Math.toDegrees(-t*0.8)),-8f,true);
            if(a.length>4 && a[4].contains("voice")){
                for(int i=0;i<pcm.length;i++) pcm[i]=(byte)(Math.sin((t*1000+i/32.0)*0.05)*60);
                c.sendVoice(Base64.getEncoder().encodeToString(pcm));
            }
            int sec=(int)((System.currentTimeMillis()-t0)/1000);
            if(sec>=4 && sec-lastMsg>=5){ lastMsg=sec; c.sendChat("第 "+sec+" 秒巡游中 · 坐标 "+String.format("%.1f, %.1f",x,z)); }
            Array<NetClient.ChatEvent> cs=c.drainChats(); for(NetClient.ChatEvent e:cs) System.out.println("chat "+e.from+": "+e.text);
            Thread.sleep(220);
        }
        c.disconnect();
    }
}

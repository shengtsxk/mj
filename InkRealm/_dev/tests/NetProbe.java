import inkrealm.net.NetClient;
import com.badlogic.gdx.utils.Array;
import java.util.Base64;

public class NetProbe {
    static void sleep(long ms){ try{Thread.sleep(ms);}catch(Exception e){} }
    static int passed=0, failed=0;
    static void check(String name, boolean ok, String detail){ if(ok){passed++;System.out.println("PASS  "+name+"  "+(detail==null?"":detail));} else {failed++;System.out.println("FAIL  "+name+"  "+(detail==null?"":detail));} }
    public static void main(String[] a) throws Exception {
        String host="127.0.0.1"; int port=25570;
        NetClient c1=NetClient.connect(host,port,4000), c2=NetClient.connect(host,port,4000);
        c1.auth("qinglan","pass1234","1.0.0"); NetClient.AuthResult r1=c1.awaitAuth(6000);
        c2.auth("moke","pass1234","1.0.0"); NetClient.AuthResult r2=c2.awaitAuth(6000);
        check("双客户端登录/自动开户", r1.ok && r2.ok, r1.message+" | "+r2.message+" server="+c1.serverName+" seed="+c1.seed+" type="+c1.worldType+" mode="+c1.mode+" edits="+(c1.edits!=null));
        sleep(500); c1.drainJoined(); c2.drainJoined();
        // wrong password must fail
        NetClient c3=NetClient.connect(host,port,4000); c3.auth("qinglan","wrongpw","1.0.0"); NetClient.AuthResult r3=c3.awaitAuth(5000);
        check("错误密码被拒绝", !r3.ok && c3.authState!=1, r3.message); c3.disconnect();
        // chat
        c2.sendChat("你好，山河"); sleep(500);
        Array<NetClient.ChatEvent> chats=c1.drainChats();
        check("房间广播聊天", chats.size>0 && chats.get(chats.size-1).from.equals("moke") && chats.get(chats.size-1).text.equals("你好，山河"), chats.size>0?chats.get(0).from+": "+chats.get(0).text:"none");
        // movement relay
        c2.sendMove(12.5f,44.0f,-7.25f,90f,5f,true); sleep(400);
        Array<NetClient.MoveEvent> mv=c1.drainMoves(); boolean mok=false; for(NetClient.MoveEvent e:mv) if(e.name.equals("moke")&&Math.abs(e.x-12.5f)<0.01f&&Math.abs(e.z+7.25f)<0.01f) mok=true;
        check("玩家位置同步", mok, mv.size>0?mv.get(0).name+" "+mv.get(0).x+","+mv.get(0).y+","+mv.get(0).z:"none");
        // block sync
        c2.sendBlock(5,44,9,11); sleep(400);
        Array<NetClient.BlockEvent> be=c1.drainBlocks(); boolean bok=false; for(NetClient.BlockEvent e:be) if(e.x==5&&e.y==44&&e.z==9&&e.id==11) bok=true;
        check("方块编辑同步", bok, be.size>0?be.get(0).x+","+be.get(0).y+","+be.get(0).z+" -> "+be.get(0).id:"none");
        // block edit persisted on server edits
        // friend flow
        c1.friendReq("moke"); sleep(450);
        Array<String> reqs=c2.drainFriendRequests();
        check("好友申请送达", reqs.size>0 && reqs.get(0).equals("qinglan"), reqs.size>0?reqs.get(0):"none");
        c2.friendAccept("qinglan"); sleep(500);
        Array<String> ev1=c1.drainFriendEvents(); Array<String> ev2=c2.drainFriendEvents();
        String soc=c1.social==null?"null":c1.social.toJson(com.badlogic.gdx.utils.JsonWriter.OutputType.json);
        check("接受好友并同步关系", soc.contains("moke") && soc.contains("qinglan"), "v="+c1.socialVersion+" social="+soc+" ev1="+ev1+" ev2="+ev2);
        // dm
        c2.sendDm("qinglan","来江南看烟雨"); sleep(450);
        Array<NetClient.DmEvent> ds=c1.drainDms();
        check("好友私信送达", ds.size>0 && ds.get(0).from.equals("moke") && ds.get(0).text.equals("来江南看烟雨"), ds.size>0?ds.get(0).from+": "+ds.get(0).text:"none");
        // voice relay
        byte[] pcm=new byte[1280]; for(int i=0;i<pcm.length;i++) pcm[i]=(byte)(i*7);
        c2.sendVoice(Base64.getEncoder().encodeToString(pcm)); sleep(600);
        Array<NetClient.VoiceEvent> vs=c1.drainVoices();
        boolean vok=false; if(vs.size>0){ byte[] got=Base64.getDecoder().decode(vs.get(0).data); vok=java.util.Arrays.equals(got,pcm)&&vs.get(0).from.equals("moke"); }
        check("语音帧实时转发(完整PCM)", vok, vs.size>0?vs.get(0).from+" bytes="+Base64.getDecoder().decode(vs.get(0).data).length:"none");
        // time sync
        sleep(5500); float t0=c1.timeOfDay; sleep(7000); float t1=c1.timeOfDay;
        check("服务器时间同步", t1!=t0 && t1>0 && t1<1, t0+" -> "+t1);
        // disconnect notice
        c2.disconnect(); sleep(700); Array<String> left=c1.drainLeft(); boolean lok=false; for(String s:left) if("moke".equals(s)) lok=true;
        check("离房通知", lok, left.toString());
        // reconnect with same account
        NetClient c4=NetClient.connect(host,port,4000); c4.auth("moke","pass1234","1.0.0"); NetClient.AuthResult r4=c4.awaitAuth(6000);
        check("同账号再次登录并保留好友", r4.ok && c4.social!=null && c4.social.toJson(com.badlogic.gdx.utils.JsonWriter.OutputType.json).contains("qinglan"), r4.message+" social="+(c4.social==null?"null":c4.social.toJson(com.badlogic.gdx.utils.JsonWriter.OutputType.json)));
        c4.disconnect(); c1.disconnect(); sleep(300);
        System.out.println("RESULT passed="+passed+" failed="+failed);
        if(failed>0) System.exit(1);
    }
}

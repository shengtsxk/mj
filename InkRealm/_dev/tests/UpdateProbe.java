import inkrealm.launcher.HotUpdater;
import java.io.File;
import java.util.List;
public class UpdateProbe {
    public static void main(String[] a) throws Exception {
        File home = new File(a[0]); String url = a[1];
        String json = HotUpdater.fetchText(url);
        HotUpdater.Manifest m = HotUpdater.parseManifest(json);
        List<HotUpdater.UpdateFile> plan = HotUpdater.plan(home, m);
        System.out.println("manifest=" + m.version + " title=" + m.title + " files=" + m.files.size() + " plan=" + plan.size());
        System.out.println(HotUpdater.describePlan(home, m, plan));
        try {
            HotUpdater.ApplyResult r = HotUpdater.apply(home, url, m, plan, new HotUpdater.Progress() {
                public void report(String p, float f, String msg) { System.out.printf("  [%s %.0f%%] %s%n", p, f * 100, msg); }
            });
            System.out.println("OK hot=" + (r.applied - r.restartNeeded.size()) + " nextLaunch=" + r.restartNeeded + " bytes=" + r.bytes + " saved=" + r.saved);
            System.out.println("installedVersion=" + HotUpdater.installedVersion(home));
            System.out.println("REPLAN=" + HotUpdater.plan(home, m).size());
        } catch (Exception e) {
            System.out.println("FAILED " + e.getMessage());
            System.out.println("installedVersion=" + HotUpdater.installedVersion(home));
            System.exit(3);
        }
    }
}

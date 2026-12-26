import net.fabricmc.api.EnvType;
import net.fabricmc.loader.impl.launch.knot.Knot;

public final class Boot {
    public static void main(String[] args) {
        try {
            var loader = new Knot(EnvType.CLIENT).init(new String[]{"--gameDir", ".", "--version", "26.3"});
            loader.loadClass("dev.creeperdiversity.Probe").getMethod("run").invoke(null);
            System.exit(0);
        } catch (Throwable failure) {
            failure.printStackTrace();
            System.exit(1);
        }
    }
}

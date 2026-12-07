import com.mojang.blaze3d.vertex.PoseStack;
import com.thechesspeadoor.client.render.model.ChessMonsterModel;
import com.thechesspeadoor.client.render.model.GiantChessMonsterModel;
import com.thechesspeadoor.client.render.state.GiantChessMonsterRenderState;
import com.thechesspeadoor.entity.boss.BossPhase;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Vector3f;

/** args: phase:time:emerge:yRot:xRot ... ; prints "P i" then "C path idx" + 8 corners (model px). */
public class BossHarness {
    public static void main(String[] args) {
        ModelPart root = ChessMonsterModel.createBodyLayer().bakeRoot();
        GiantChessMonsterModel m = new GiantChessMonsterModel(root);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < args.length; i++) {
            String[] f = args[i].split(":");
            GiantChessMonsterRenderState s = new GiantChessMonsterRenderState();
            s.phase = BossPhase.valueOf(f[0]);
            s.previousPhase = s.phase;
            s.phaseTime = Float.parseFloat(f[1]);
            s.emerge = Float.parseFloat(f[2]);
            s.yRot = Float.parseFloat(f[3]);
            s.xRot = Float.parseFloat(f[4]);
            s.ageInTicks = 100 + s.phaseTime;
            s.seed = 0;
            m.setupAnim(s);
            out.append("P ").append(i).append('\n');
            PoseStack ps = new PoseStack();
            root.visit(ps, (pose, path, idx, cube) -> {
                out.append("C ").append(path.isEmpty() ? "-" : path).append(' ').append(idx);
                for (int c = 0; c < 8; c++) {
                    Vector3f v = new Vector3f((c & 1) == 0 ? cube.minX : cube.maxX, (c & 2) == 0 ? cube.minY : cube.maxY,
                            (c & 4) == 0 ? cube.minZ : cube.maxZ).div(16.0F);
                    pose.pose().transformPosition(v);
                    out.append(' ').append(v.x * 16).append(' ').append(v.y * 16).append(' ').append(v.z * 16);
                }
                out.append('\n');
            });
        }
        System.out.print(out);
    }
}

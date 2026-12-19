package me.mss1r.axiomata.update;
import net.minecraftforge.fml.VersionChecker;
import net.minecraft.network.chat.Component;
import java.util.Optional;

public final class UpdateNotice {
    private final UpdateNoticeState state;

    public UpdateNotice(String modId, int projectId) {
        state = new UpdateNoticeState(modId, projectId);
    }

    public boolean finished() { return state.finished(); }
    public Optional<Component> take(VersionChecker.CheckResult result) {
        return state.take(result.status() == VersionChecker.Status.PENDING,
                result.status() == VersionChecker.Status.OUTDATED || result.status() == VersionChecker.Status.BETA_OUTDATED,
                result.target() == null ? null : result.target().toString(), result.url());
    }
}

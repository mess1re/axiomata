package me.mss1r.axiomata.client;

import java.util.function.BooleanSupplier;
import dev.architectury.event.events.client.ClientTickEvent;
import me.mss1r.axiomata.update.UpdateNotice;
import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.VersionChecker;

public final class UpdateNotifier {
    private final String modId;
    private final BooleanSupplier enabled;
    private final UpdateNotice notice;
    private int ticksUntilCheck = 100;

    private UpdateNotifier(String modId, int projectId, BooleanSupplier enabled) {
        this.modId = modId;
        this.enabled = enabled;
        this.notice = new UpdateNotice(modId, projectId);
    }

    public static void register(String modId, int projectId, BooleanSupplier enabled) {
        ClientTickEvent.CLIENT_POST.register(new UpdateNotifier(modId, projectId, enabled)::tick);
    }

    private void tick(Minecraft minecraft) {
        if (notice.finished() || minecraft.player == null || minecraft.screen != null
                || !enabled.getAsBoolean()) {
            return;
        }
        if (--ticksUntilCheck > 0) {
            return;
        }
        ticksUntilCheck = 100;
        ModList.get().getModContainerById(modId).ifPresent(container ->
                notice.take(VersionChecker.getResult(container.getModInfo()))
                        .ifPresent(message -> minecraft.gui.getChat().addMessage(message)));
    }
}

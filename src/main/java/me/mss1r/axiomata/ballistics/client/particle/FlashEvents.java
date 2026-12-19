package me.mss1r.axiomata.ballistics.client.particle;

import dev.architectury.event.Event;
import dev.architectury.event.EventFactory;
import net.minecraft.client.multiplayer.ClientLevel;

/** Fired once per emission, before nearby clouds merge. No extra light packets are needed. */
public final class FlashEvents {
    public static final Event<Shot> SHOT = EventFactory.createLoop();
    public static final Event<Burst> BURST = EventFactory.createLoop();

    private FlashEvents() {}

    public interface Shot {
        void onShot(ClientLevel level, double x, double y, double z,
                    float dx, float dy, float dz, float scale, boolean volley);
    }

    public interface Burst {
        void onBurst(ClientLevel level, double x, double y, double z);
    }
}

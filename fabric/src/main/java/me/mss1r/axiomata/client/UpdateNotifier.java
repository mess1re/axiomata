package me.mss1r.axiomata.client;

import java.util.function.BooleanSupplier;
import com.google.gson.JsonParser;
import dev.architectury.event.events.client.ClientTickEvent;
import me.mss1r.axiomata.update.UpdateNoticeState;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.Version;
import net.minecraft.client.Minecraft;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;

/** Fabric supplies no FML version checker, so perform one bounded asynchronous check per launch. */
public final class UpdateNotifier {
    private final String feed;
    private final String version;
    private final BooleanSupplier enabled;
    private final UpdateNoticeState notice;

    private UpdateNotifier(String modId, int projectId, String feed, BooleanSupplier enabled) {
        this.feed = feed;
        this.enabled = enabled;
        this.notice = new UpdateNoticeState(modId, projectId);
        this.version = FabricLoader.getInstance().getModContainer(modId).orElseThrow()
                .getMetadata().getVersion().getFriendlyString();
    }

    public static void register(String modId, int projectId, String feed, BooleanSupplier enabled) {
        ClientTickEvent.CLIENT_POST.register(new UpdateNotifier(modId, projectId, feed, enabled)::tick);
    }

    private static final Check NONE = new Check(false, null, null);
    private CompletableFuture<Check> check;
    private int ticks = 100;
    private void tick(Minecraft minecraft) {
        if (notice.finished() || minecraft.player == null || minecraft.screen != null || !enabled.getAsBoolean()) return;
        if (check == null) {
            if (--ticks <= 0) check = CompletableFuture.supplyAsync(this::fetch).exceptionally(error -> NONE);
        } else if (check.isDone()) {
            Check result = check.join();
            notice.take(false, result.outdated(), result.target(), result.url()).ifPresent(minecraft.player::sendSystemMessage);
        }
    }

    private Check fetch() {
        try {
            var connection = URI.create(feed).toURL().openConnection();
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(5000);
            connection.setRequestProperty("User-Agent", "ModUpdates/" + version + " Fabric");
            byte[] bytes;
            try (var stream = connection.getInputStream()) { bytes = stream.readNBytes(65537); }
            if (bytes.length > 65536) return NONE;
            var data = JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject();
            var minecraft = FabricLoader.getInstance().getModContainer("minecraft").orElseThrow().getMetadata().getVersion().getFriendlyString();
            var promos = data.getAsJsonObject("promos");
            var latest = promos == null ? null : promos.get(minecraft + "-latest");
            if (latest == null) return NONE;
            String target = latest.getAsString();
            String url = data.has("homepage") ? data.get("homepage").getAsString() : null;
            return new Check(Version.parse(target).compareTo(Version.parse(version)) > 0, target, url);
        } catch (Exception ignored) { return NONE; }
    }
    private record Check(boolean outdated, String target, String url) {}
}

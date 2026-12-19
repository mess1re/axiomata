package me.mss1r.axiomata.update;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;

import java.net.URI;
import java.util.Optional;

/** Loader-neutral formatting and once-per-launch state for update notices. */
public final class UpdateNoticeState {
    private final String prefix;
    private final int projectId;
    private boolean finished;

    public UpdateNoticeState(String modId, int projectId) {
        this.prefix = "message." + modId + ".update.";
        this.projectId = projectId;
    }

    public boolean finished() {
        return finished;
    }

    public Optional<Component> take(boolean pending, boolean outdated, String target, String url) {
        if (finished || pending) return Optional.empty();
        finished = true;
        if (!outdated || target == null) return Optional.empty();

        Component link = Component.translatable(prefix + "open")
                .withStyle(style -> style.withColor(ChatFormatting.YELLOW).withUnderlined(true)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, downloadUrl(url))));
        return Optional.of(Component.translatable(prefix + "available", target)
                .append(" ").append(link));
    }

    private String downloadUrl(String url) {
        if (url != null) {
            try {
                URI uri = URI.create(url);
                if ("https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null) {
                    return url;
                }
            } catch (IllegalArgumentException ignored) {
            }
        }
        return "https://www.curseforge.com/projects/" + projectId;
    }
}

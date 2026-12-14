package me.mss1r.axiomata.ballistics.profile;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import java.io.IOException;
import java.util.HashMap;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import me.mss1r.axiomata.PackPriority;
import me.mss1r.axiomata.ResourceIds;
import me.mss1r.axiomata.data.profile.JsonProfileReloadListener;
import me.mss1r.axiomata.data.profile.ProfileCatalog;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

/** Resolve named materials from this reload's resources, even when listeners prepare in parallel. */
public final class MaterialProfileLoader<T> extends JsonProfileReloadListener<T> {
    public MaterialProfileLoader(String directory, String label, Codec<T> codec, Function<T, Optional<String>> validator,
                                 ProfileCatalog<T> destination, Function<JsonElement, Optional<String>> format) {
        super(directory, label, codec, validator, destination, format);
    }

    @Override
    protected Consumer<JsonElement> prepareReferences(ResourceManager resources) {
        var cache = new HashMap<ResourceLocation, JsonObject>();
        return json -> {
            if (!json.isJsonObject()) return;
            var root = json.getAsJsonObject();
            for (String key : java.util.List.of("material", "impactMaterial", "bodyMaterial")) {
                if (root.has(key)) expand(root, key, resources, cache);
            }
            if (root.has("groups") && root.get("groups").isJsonObject()) {
                var groups = root.getAsJsonObject("groups");
                for (String key : groups.keySet()) expand(groups, key, resources, cache);
            }
        };
    }

    private static void expand(JsonObject root, String key, ResourceManager resources,
                               HashMap<ResourceLocation, JsonObject> cache) {
        var value = root.get(key);
        if (value.isJsonObject()) return; // Existing packs can still supply an inline profile.
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString())
            throw new IllegalArgumentException("Expected material id or object for " + key);
        var id = ResourceLocation.tryParse(value.getAsString());
        if (id == null) throw new IllegalArgumentException("Invalid material " + value);
        root.add(key, cache.computeIfAbsent(id, name -> read(resources, name)));
    }

    private static JsonObject read(ResourceManager resources, ResourceLocation name) {
        var path = ResourceIds.id(name.getNamespace(), "definitions/materials/" + name.getPath() + ".json");
        var stack = PackPriority.datapacksOverMods(resources.getResourceStack(path));
        if (stack.isEmpty()) throw new IllegalArgumentException("Unknown material " + name);
        try (var reader = stack.get(stack.size() - 1).openAsReader()) {
            var json = com.google.gson.JsonParser.parseReader(reader).getAsJsonObject();
            var decoded = ImpactMaterialProfile.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, json)
                    .result().orElseThrow(() -> new IllegalArgumentException("Invalid material " + name));
            decoded.validationError().ifPresent(error -> { throw new IllegalArgumentException(name + ": " + error); });
            return json;
        } catch (IOException e) {
            throw new IllegalArgumentException("Cannot read material " + name, e);
        }
    }
}

package com.dreamtvs.fabric;

//? if fabric {
/*import com.dreamtvs.DreamTvs;
import com.dreamtvs.compat.CompatRecipes;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceCondition;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditionType;
//? if >=26.4 {
/^import net.minecraft.core.HolderGetter;
^///?} else if >=1.21.2 {
/^import net.minecraft.resources.RegistryOps;
^///?} else
import net.minecraft.core.HolderLookup;
import org.jetbrains.annotations.Nullable;

/^*
 * {@code "fabric:load_conditions": [{"condition": "dreamtvs:recipe_source", "source": "mekanism", "method":
 * "crafting"}]}: the recipe loads only when it's the active compat recipe (docs/DEVELOPMENT.md).
 ^/
public record RecipeSourceCondition(String source, String method) implements ResourceCondition {
    public static final MapCodec<RecipeSourceCondition> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.STRING.fieldOf("source").forGetter(RecipeSourceCondition::source),
            Codec.STRING.fieldOf("method").forGetter(RecipeSourceCondition::method)
    ).apply(i, RecipeSourceCondition::new));
    public static final ResourceConditionType<RecipeSourceCondition> TYPE =
            ResourceConditionType.create(DreamTvs.id("recipe_source"), CODEC);

    @Override
    public ResourceConditionType<?> getType() {
        return TYPE;
    }

    @Override
    //? if >=26.4 {
    /^public boolean test(@Nullable HolderGetter.Provider registryLookup) {
    ^///?} else if >=1.21.2 {
    /^public boolean test(@Nullable RegistryOps.RegistryInfoLookup registryLookup) {
    ^///?} else
    public boolean test(@Nullable HolderLookup.Provider registryLookup) {
        return CompatRecipes.isSelected(source, method);
    }
}
*///?}

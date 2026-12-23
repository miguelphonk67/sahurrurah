package com.ahorcado.client;

import com.ahorcado.AhorcadoMod;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.model.GeoModel;

/** Modelo GeckoLib sin animaciones: geo/<name>.geo.json + textures/entity/<name>.png */
public class SimpleModel<T extends GeoAnimatable> extends GeoModel<T> {
    private final String name;

    public SimpleModel(String name) { this.name = name; }

    @Override public ResourceLocation getModelResource(T a) { return new ResourceLocation(AhorcadoMod.ID, "geo/" + name + ".geo.json"); }
    @Override public ResourceLocation getTextureResource(T a) { return new ResourceLocation(AhorcadoMod.ID, "textures/entity/" + name + ".png"); }
    @Override public ResourceLocation getAnimationResource(T a) { return new ResourceLocation(AhorcadoMod.ID, "animations/empty.animation.json"); }
}

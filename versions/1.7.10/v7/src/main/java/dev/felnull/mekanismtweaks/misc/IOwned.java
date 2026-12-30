package dev.felnull.mekanismtweaks.misc;

import com.mojang.authlib.GameProfile;

/** A tile that keeps the player who placed it as its owner, as Mekanism 8 keeps none. */
public interface IOwned {

    void nin$setOwner(GameProfile owner);

}

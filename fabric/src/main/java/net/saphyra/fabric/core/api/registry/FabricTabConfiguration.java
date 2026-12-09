package net.saphyra.fabric.core.api.registry;

import net.minecraft.resources.Identifier;

/** Search and ordering options associated with one Fabric creative tab. */
record FabricTabConfiguration(boolean searchBar, Identifier predecessor) {}

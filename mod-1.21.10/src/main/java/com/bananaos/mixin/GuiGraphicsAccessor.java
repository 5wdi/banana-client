package com.bananaos.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.render.state.GuiRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets our shapes be added to the interface as one piece. */
@Mixin(GuiGraphics.class)
public interface GuiGraphicsAccessor {
	@Accessor("guiRenderState")
	GuiRenderState bananaos$state();
}

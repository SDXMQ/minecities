package com.minecolonies.core.client.rts;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.IKeyConflictContext;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.client.settings.KeyModifier;
import net.minecraftforge.common.util.Lazy;
import org.jetbrains.annotations.NotNull;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * Rebindable keys of RTS mode. Zone types are additionally selectable with the hotbar number keys while in RTS mode.
 */
public final class RtsKeyMappings
{
    public static final String CATEGORY = "key.minecolonies.categories.rts";

    public static final Lazy<KeyMapping> TOGGLE_RTS_CAMERA     = Lazy.of(() -> new KeyMapping(
      "key.minecolonies.rts.toggle_camera", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F4, CATEGORY));
    public static final Lazy<KeyMapping> CYCLE_ZONE_TYPE       = key("cycle_zone", GLFW.GLFW_KEY_G);
    public static final Lazy<KeyMapping> TOGGLE_DELETE_MODE    = key("toggle_delete", GLFW.GLFW_KEY_X);
    public static final Lazy<KeyMapping> CYCLE_CITIZEN_JOB     = key("cycle_job", GLFW.GLFW_KEY_J);
    public static final Lazy<KeyMapping> TOGGLE_PLACEMENT_MODE = key("toggle_placement_mode", GLFW.GLFW_KEY_B);
    public static final Lazy<KeyMapping> ROTATE_LEFT           = key("rotate_left", GLFW.GLFW_KEY_Q);
    public static final Lazy<KeyMapping> ROTATE_RIGHT          = key("rotate_right", GLFW.GLFW_KEY_E);
    public static final Lazy<KeyMapping> FOCUS_TOWN_HALL       = key("focus_town_hall", GLFW.GLFW_KEY_V);
    public static final Lazy<KeyMapping> TOGGLE_HELP           = key("toggle_help", GLFW.GLFW_KEY_H);
    public static final Lazy<KeyMapping> FIND_IDLE_CITIZEN     = key("find_idle", GLFW.GLFW_KEY_PERIOD);
    public static final Lazy<KeyMapping> CYCLE_SPEED           = key("cycle_speed", GLFW.GLFW_KEY_F);
    public static final Lazy<KeyMapping> TOGGLE_CITY_PANEL     = key("toggle_city_panel", GLFW.GLFW_KEY_C);
    public static final Lazy<KeyMapping> UNDO                  = Lazy.of(() -> new KeyMapping(
      "key.minecolonies.rts.undo",
      RtsContext.INSTANCE,
      KeyModifier.CONTROL,
      InputConstants.Type.KEYSYM,
      GLFW.GLFW_KEY_Z,
      CATEGORY));

    /**
     * Keys that only act while RTS mode is open and no screen is shown. They do not conflict with in-game keys,
     * because the two are never meant to act at the same time; RTS mode swallows the vanilla keys it shadows.
     */
    private enum RtsContext implements IKeyConflictContext
    {
        INSTANCE;

        @Override
        public boolean isActive()
        {
            return RtsController.isActive() && Minecraft.getInstance().screen == null;
        }

        @Override
        public boolean conflicts(@NotNull final IKeyConflictContext other)
        {
            return other == this;
        }
    }

    private RtsKeyMappings()
    {
    }

    @NotNull
    private static Lazy<KeyMapping> key(@NotNull final String name, final int defaultKey)
    {
        return Lazy.of(() -> new KeyMapping("key.minecolonies.rts." + name, RtsContext.INSTANCE, InputConstants.Type.KEYSYM, defaultKey, CATEGORY));
    }

    @NotNull
    public static List<Lazy<KeyMapping>> all()
    {
        return List.of(
          TOGGLE_RTS_CAMERA,
          CYCLE_ZONE_TYPE,
          TOGGLE_DELETE_MODE,
          CYCLE_CITIZEN_JOB,
          TOGGLE_PLACEMENT_MODE,
          ROTATE_LEFT,
          ROTATE_RIGHT,
          FOCUS_TOWN_HALL,
          TOGGLE_HELP,
          FIND_IDLE_CITIZEN,
          CYCLE_SPEED,
          TOGGLE_CITY_PANEL,
          UNDO);
    }

    public static void register(@NotNull final RegisterKeyMappingsEvent event)
    {
        all().forEach(mapping -> event.register(mapping.get()));
    }

    /**
     * Drains pending presses so a key pressed outside RTS mode does not fire when RTS mode starts.
     */
    public static void drainAll()
    {
        for (final Lazy<KeyMapping> mapping : all())
        {
            if (mapping != TOGGLE_RTS_CAMERA)
            {
                while (mapping.get().consumeClick())
                {
                    // discard
                }
            }
        }
    }
}

package com.minecolonies.core.rts;

import com.minecolonies.api.blocks.AbstractBlockHut;
import com.minecolonies.api.blocks.ModBlocks;
import com.minecolonies.api.colony.jobs.ModJobs;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/**
 * Zone categories a player can paint in RTS mode. Each zone maps to the MineColonies hut that services it
 * and to the job a citizen gets when ordered to work inside the zone.
 */
public enum RtsZoneType implements StringRepresentable
{
    // Catalog order: the toolbar lists each category's types in declaration order. Ids are stable and independent of it.
    RESIDENTIAL(0, "residential", 0x33D940, "residence", null, () -> ModBlocks.blockHutHome, RtsZoneCategory.HOUSING),
    TAVERN(7, "tavern", 0x6FD96F, "tavern", null, () -> ModBlocks.blockHutTavern, RtsZoneCategory.HOUSING),
    LOGGING(1, "logging", 0x94612E, "lumberjack", ModJobs.LUMBERJACK_ID, () -> ModBlocks.blockHutLumberjack, RtsZoneCategory.RESOURCES),
    MINING(2, "mining", 0x8C949E, "miner", ModJobs.MINER_ID, () -> ModBlocks.blockHutMiner, RtsZoneCategory.RESOURCES),
    PLANTATION(8, "plantation", 0x7BA33A, "plantation", ModJobs.PLANTER_ID, () -> ModBlocks.blockHutPlantation, RtsZoneCategory.RESOURCES),
    FLORIST(9, "florist", 0xE878C8, "florist", ModJobs.FLORIST_ID, () -> ModBlocks.blockHutFlorist, RtsZoneCategory.RESOURCES),
    BEEKEEPER(10, "beekeeper", 0xE8B030, "beekeeper", ModJobs.BEEKEEPER_ID, () -> ModBlocks.blockHutBeekeeper, RtsZoneCategory.RESOURCES),
    COMPOSTER(11, "composter", 0x6B5530, "composter", ModJobs.COMPOSTER_ID, () -> ModBlocks.blockHutComposter, RtsZoneCategory.RESOURCES),
    NETHER(12, "nether", 0xA02A2A, "netherworker", ModJobs.NETHERWORKER_ID, () -> ModBlocks.blockHutNetherWorker, RtsZoneCategory.RESOURCES),
    FARMING(3, "farming", 0xF2D12E, "farmer", ModJobs.FARMER_ID, () -> ModBlocks.blockHutFarmer, RtsZoneCategory.FOOD),
    FISHERY(13, "fishery", 0x3FA7D6, "fisherman", ModJobs.FISHERMAN_ID, () -> ModBlocks.blockHutFisherman, RtsZoneCategory.FOOD),
    BAKERY(14, "bakery", 0xE0A050, "baker", ModJobs.BAKER_ID, () -> ModBlocks.blockHutBaker, RtsZoneCategory.FOOD),
    RESTAURANT(15, "restaurant", 0xF07850, "cook", ModJobs.COOK_ID, () -> ModBlocks.blockHutCook, RtsZoneCategory.FOOD),
    KITCHEN(16, "kitchen", 0xD86040, "kitchen", ModJobs.CHEF_ID, () -> ModBlocks.blockHutKitchen, RtsZoneCategory.FOOD),
    SHEEP_FARM(17, "sheep_farm", 0xEDEDED, "shepherd", ModJobs.SHEPHERD_ID, () -> ModBlocks.blockHutShepherd, RtsZoneCategory.FOOD),
    CATTLE_FARM(18, "cattle_farm", 0x8A5A3A, "cowboy", ModJobs.COWBOY_ID, () -> ModBlocks.blockHutCowboy, RtsZoneCategory.FOOD),
    PIG_FARM(19, "pig_farm", 0xF0A0A0, "swineherder", ModJobs.SWINE_HERDER_ID, () -> ModBlocks.blockHutSwineHerder, RtsZoneCategory.FOOD),
    CHICKEN_FARM(20, "chicken_farm", 0xF5E6B0, "chickenherder", ModJobs.CHICKEN_HERDER_ID, () -> ModBlocks.blockHutChickenHerder, RtsZoneCategory.FOOD),
    RABBIT_FARM(21, "rabbit_farm", 0xC8A880, "rabbithutch", ModJobs.RABBIT_ID, () -> ModBlocks.blockHutRabbitHutch, RtsZoneCategory.FOOD),
    SAWMILL(22, "sawmill", 0xB98A50, "sawmill", ModJobs.SAWMILL_ID, () -> ModBlocks.blockHutSawmill, RtsZoneCategory.INDUSTRY),
    BLACKSMITH(23, "blacksmith", 0x5A5A66, "blacksmith", ModJobs.BLACKSMITH_ID, () -> ModBlocks.blockHutBlacksmith, RtsZoneCategory.INDUSTRY),
    STONEMASON(24, "stonemason", 0xA0A0A0, "stonemason", ModJobs.STONEMASON_ID, () -> ModBlocks.blockHutStonemason, RtsZoneCategory.INDUSTRY),
    SMELTERY(25, "smeltery", 0xE06A20, "smeltery", ModJobs.SMELTER_ID, () -> ModBlocks.blockHutSmeltery, RtsZoneCategory.INDUSTRY),
    BRICKWORKS(26, "brickworks", 0xB04A3A, "stonesmeltery", ModJobs.STONE_SMELTERY_ID, () -> ModBlocks.blockHutStoneSmeltery, RtsZoneCategory.INDUSTRY),
    CRUSHER(27, "crusher", 0x7A7A70, "crusher", ModJobs.CRUSHER_ID, () -> ModBlocks.blockHutCrusher, RtsZoneCategory.INDUSTRY),
    SIFTER(28, "sifter", 0xC0B080, "sifter", ModJobs.SIFTER_ID, () -> ModBlocks.blockHutSifter, RtsZoneCategory.INDUSTRY),
    DYER(29, "dyer", 0xD050D0, "dyer", ModJobs.DYER_ID, () -> ModBlocks.blockHutDyer, RtsZoneCategory.INDUSTRY),
    FLETCHER(30, "fletcher", 0x90C060, "fletcher", ModJobs.FLETCHER_ID, () -> ModBlocks.blockHutFletcher, RtsZoneCategory.INDUSTRY),
    GLASSWORKS(31, "glassworks", 0xA8E0F0, "glassblower", ModJobs.GLASSBLOWER_ID, () -> ModBlocks.blockHutGlassblower, RtsZoneCategory.INDUSTRY),
    MECHANIC(32, "mechanic", 0xC07030, "mechanic", ModJobs.MECHANIC_ID, () -> ModBlocks.blockHutMechanic, RtsZoneCategory.INDUSTRY),
    CONCRETE(33, "concrete", 0x9090B0, "concretemixer", ModJobs.CONCRETE_ID, () -> ModBlocks.blockHutConcreteMixer, RtsZoneCategory.INDUSTRY),
    ALCHEMIST(34, "alchemist", 0x9A40C0, "alchemist", ModJobs.ALCHEMIST_ID, () -> ModBlocks.blockHutAlchemist, RtsZoneCategory.INDUSTRY),
    ENCHANTER(35, "enchanter", 0x7040E0, "enchanter", ModJobs.ENCHANTER_ID, () -> ModBlocks.blockHutEnchanter, RtsZoneCategory.INDUSTRY),
    UNIVERSITY(36, "university", 0x4FD1C5, "university", ModJobs.RESEARCHER_ID, () -> ModBlocks.blockHutUniversity, RtsZoneCategory.SERVICES),
    SCHOOL(37, "school", 0x60B0F0, "school", ModJobs.TEACHER_ID, () -> ModBlocks.blockHutSchool, RtsZoneCategory.SERVICES),
    LIBRARY(38, "library", 0x8070D0, "library", ModJobs.STUDENT_ID, () -> ModBlocks.blockHutLibrary, RtsZoneCategory.SERVICES),
    HOSPITAL(39, "hospital", 0xF05060, "hospital", ModJobs.HEALER_ID, () -> ModBlocks.blockHutHospital, RtsZoneCategory.SERVICES),
    GRAVEYARD(40, "graveyard", 0x505060, "graveyard", ModJobs.UNDERTAKER_ID, () -> ModBlocks.blockHutGraveyard, RtsZoneCategory.SERVICES),
    DEFENSE(5, "defense", 0xEB3838, "guardtower", ModJobs.KNIGHT_ID, () -> ModBlocks.blockHutGuardTower, RtsZoneCategory.MILITARY),
    BARRACKS(41, "barracks", 0xC03030, "barracks", null, () -> ModBlocks.blockHutBarracks, RtsZoneCategory.MILITARY),
    ARCHERY(42, "archery", 0xD07040, "archery", ModJobs.ARCHER_TRAINING_ID, () -> ModBlocks.blockHutArchery, RtsZoneCategory.MILITARY),
    COMBAT_ACADEMY(43, "combat_academy", 0xA02040, "combatacademy", ModJobs.KNIGHT_TRAINING_ID, () -> ModBlocks.blockHutCombatAcademy, RtsZoneCategory.MILITARY),
    STABLE(44, "stable", 0x9A6A40, "stable", ModJobs.STABLEMASTER_ID, () -> ModBlocks.blockHutStable, RtsZoneCategory.MILITARY),
    BUILDER(6, "builder", 0xF28C26, "builder", ModJobs.BUILDER_ID, () -> ModBlocks.blockHutBuilder, RtsZoneCategory.INFRASTRUCTURE),
    STORAGE(4, "storage", 0x3885F2, "warehouse", ModJobs.DELIVERY_ID, () -> ModBlocks.blockHutWareHouse, RtsZoneCategory.INFRASTRUCTURE),
    COURIER(45, "courier", 0x5AA0F2, "deliveryman", ModJobs.DELIVERY_ID, () -> ModBlocks.blockHutDeliveryman, RtsZoneCategory.INFRASTRUCTURE);

    private final int                             id;
    private final String                          serializedName;
    private final int                             rgb;
    private final String                          schematicName;
    @Nullable
    private final ResourceLocation                defaultJobId;
    private final Supplier<AbstractBlockHut<?>>   hutBlock;
    private final RtsZoneCategory                 category;

    RtsZoneType(
      final int id,
      final String serializedName,
      final int rgb,
      final String schematicName,
      @Nullable final ResourceLocation defaultJobId,
      final Supplier<AbstractBlockHut<?>> hutBlock,
      final RtsZoneCategory category)
    {
        this.id = id;
        this.serializedName = serializedName;
        this.rgb = rgb;
        this.schematicName = schematicName;
        this.defaultJobId = defaultJobId;
        this.hutBlock = hutBlock;
        this.category = category;
    }

    public RtsZoneCategory category()
    {
        return category;
    }

    /**
     * Stable numeric id used for NBT and network serialization. Never reorder.
     */
    public int id()
    {
        return id;
    }

    public String translationKey()
    {
        return "minecolonies.rts.zone." + serializedName;
    }

    public String shortTranslationKey()
    {
        return translationKey() + ".short";
    }

    @NotNull
    public Component displayName()
    {
        return Component.translatable(translationKey());
    }

    @NotNull
    public Component shortName()
    {
        return Component.translatable(shortTranslationKey());
    }

    public int rgb()
    {
        return rgb;
    }

    public float red()
    {
        return ((rgb >> 16) & 0xFF) / 255.0F;
    }

    public float green()
    {
        return ((rgb >> 8) & 0xFF) / 255.0F;
    }

    public float blue()
    {
        return (rgb & 0xFF) / 255.0F;
    }

    public int argbColor(final int alpha)
    {
        return (Mth.clamp(alpha, 0, 255) << 24) | rgb;
    }

    /**
     * Base schematic name (without level suffix) of the hut that services this zone.
     */
    public String schematicName()
    {
        return schematicName;
    }

    @Nullable
    public ResourceLocation defaultJobId()
    {
        return defaultJobId;
    }

    @Nullable
    public AbstractBlockHut<?> hutBlock()
    {
        return hutBlock.get();
    }

    public RtsZoneType next()
    {
        final RtsZoneType[] all = values();
        return all[(ordinal() + 1) % all.length];
    }

    public static RtsZoneType byId(final int id)
    {
        for (final RtsZoneType type : values())
        {
            if (type.id == id)
            {
                return type;
            }
        }
        return RESIDENTIAL;
    }

    @NotNull
    @Override
    public String getSerializedName()
    {
        return serializedName;
    }
}

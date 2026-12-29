package plantgame;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** One block per plant type. Growth is driven by the game's timer; mutations are block properties. */
public class PlantCropBlock extends Block {
    public static final IntegerProperty AGE = IntegerProperty.create("age", 0, 3);
    public static final IntegerProperty SIZE = IntegerProperty.create("size", 0, 2);
    public static final BooleanProperty GILDED = BooleanProperty.create("gilded");
    public static final BooleanProperty WARPED = BooleanProperty.create("warped");
    public static final BooleanProperty FERTILIZED = BooleanProperty.create("fertilized");
    public static final BooleanProperty CHANCE = BooleanProperty.create("chance");

    public PlantCropBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AGE, SIZE, GILDED, WARPED, FERTILIZED, CHANCE);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Block.box(2, 0, 2, 14, 4 + state.getValue(AGE) * 4, 14);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    public BlockState stateFor(Game.Plant plant) {
        Game.Seed s = plant.seed;
        int age = plant.ready() ? 3 : (int) Math.max(0, Math.min(2, 3 * (plant.total - plant.remaining) / Math.max(1, plant.total)));
        return defaultBlockState().setValue(AGE, age)
                .setValue(SIZE, s.has("MASSIVE") ? 2 : s.has("Big") ? 1 : 0)
                .setValue(GILDED, s.has("Gilded")).setValue(WARPED, s.has("Warped"))
                .setValue(FERTILIZED, s.has("Fertilized")).setValue(CHANCE, s.has("Chance"));
    }
}

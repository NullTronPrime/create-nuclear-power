package com.nulltronprime.createnuclearpower.block;

import com.nulltronprime.createnuclearpower.registry.ModBlockEntityTypes;
import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

public class AndesiteCentrifugeBlock extends HorizontalKineticBlock implements IBE<AndesiteCentrifugeBlockEntity> {

    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);

    private static final Map<Part, Map<Direction, VoxelShape>> SHAPES = new EnumMap<>(Map.of(
            Part.COGS, turned(Shapes.or(
                    Block.box(0, 0, 0, 16, 6, 16),
                    Block.box(0, 4, 4, 6, 12, 12),
                    Block.box(6, 6, 6, 10, 11.5, 10),
                    Block.box(0.5, 11.5, 0.5, 15.5, 16, 15.5))),
            Part.BODY, turned(Shapes.or(
                    Block.box(1, 0, 1, 15, 16, 15),
                    Block.box(0, 0, 2, 1, 5, 14),
                    Block.box(3, 3, 0, 13, 13, 16),
                    Block.box(15, 3, 3, 16, 13, 13))),
            Part.COGS_TOP, turned(Shapes.or(
                    Block.box(0.5, 0, 0.5, 15.5, 4.8, 15.5),
                    Block.box(6, 4.8, 6, 10, 5.5, 10))),
            Part.BODY_MIDDLE, turned(Shapes.or(
                    Block.box(2, 0, 2, 14, 5, 14),
                    Block.box(0, 5, 0, 16, 16, 16))),
            Part.BODY_TOP, turned(Shapes.or(
                    Block.box(0, 0, 0, 16, 10.6, 16),
                    Block.box(6, 10.6, 6, 10, 14, 10)))));

    public AndesiteCentrifugeBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState()
                .setValue(HORIZONTAL_FACING, Direction.NORTH)
                .setValue(PART, Part.COGS));
    }

    private static Map<Direction, VoxelShape> turned(VoxelShape north) {
        Map<Direction, VoxelShape> shapes = new EnumMap<>(Direction.class);
        VoxelShape shape = north;
        Direction facing = Direction.NORTH;
        for (int i = 0; i < 4; i++) {
            shapes.put(facing, shape);
            VoxelShape[] next = {Shapes.empty()};
            shape.forAllBoxes((x1, y1, z1, x2, y2, z2) ->
                    next[0] = Shapes.or(next[0], Shapes.create(1 - z2, y1, x1, 1 - z1, y2, x2)));
            shape = next[0];
            facing = facing.getClockWise();
        }
        return shapes;
    }

    private static Direction side(BlockState state) {
        return state.getValue(HORIZONTAL_FACING).getClockWise();
    }

    private static BlockPos cogsPos(BlockState state, BlockPos pos) {
        Part part = state.getValue(PART);
        return pos.below(part.up).relative(side(state), -part.side);
    }

    private static BlockPos partPos(BlockState state, BlockPos cogs, Part part) {
        return cogs.relative(side(state), part.side).above(part.up);
    }

    @Nullable
    private static Part partTowards(BlockState state, Direction direction) {
        Direction side = side(state);
        if (direction.getAxis() == state.getValue(HORIZONTAL_FACING).getAxis())
            return null;
        Part part = state.getValue(PART);
        int across = part.side + (direction == side ? 1 : direction == side.getOpposite() ? -1 : 0);
        int up = part.up + direction.getStepY();
        for (Part other : Part.values())
            if (other.side == across && other.up == up)
                return other;
        return null;
    }

    private boolean isPart(BlockState state, BlockState other, Part part) {
        return other.is(this)
                && other.getValue(HORIZONTAL_FACING) == state.getValue(HORIZONTAL_FACING)
                && other.getValue(PART) == part;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder.add(PART));
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        if (state == null)
            return null;
        Level level = context.getLevel();
        for (Part part : Part.values()) {
            BlockPos pos = partPos(state, context.getClickedPos(), part);
            if (level.isOutsideBuildHeight(pos) || !level.getWorldBorder().isWithinBounds(pos)
                    || !level.getBlockState(pos).canBeReplaced(context))
                return null;
        }
        return state;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide)
            return;
        for (Part part : Part.values())
            if (part != Part.COGS)
                level.setBlock(partPos(state, pos, part), state.setValue(PART, part), Block.UPDATE_ALL);
        level.blockUpdated(pos, Blocks.AIR);
        state.updateNeighbourShapes(level, pos, Block.UPDATE_ALL);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level,
                                     BlockPos pos, BlockPos neighbourPos) {
        Part expected = partTowards(state, direction);
        if (expected != null && !isPart(state, neighbour, expected))
            return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, direction, neighbour, level, pos, neighbourPos);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative() && state.getValue(PART) != Part.COGS) {
            BlockPos cogs = cogsPos(state, pos);
            BlockState cogsState = level.getBlockState(cogs);
            if (isPart(state, cogsState, Part.COGS)) {
                level.setBlock(cogs, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                level.levelEvent(player, LevelEvent.PARTICLES_DESTROY_BLOCK, cogs, Block.getId(cogsState));
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        if (state.getValue(PART) == Part.COGS)
            return super.onSneakWrenched(state, context);
        BlockPos cogs = cogsPos(state, context.getClickedPos());
        BlockState cogsState = context.getLevel().getBlockState(cogs);
        if (!isPart(state, cogsState, Part.COGS))
            return InteractionResult.PASS;
        BlockHitResult hit = new BlockHitResult(context.getClickLocation(), context.getClickedFace(), cogs, context.isInside());
        return super.onSneakWrenched(cogsState, new UseOnContext(context.getLevel(), context.getPlayer(),
                context.getHand(), context.getItemInHand(), hit));
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return state.getValue(HORIZONTAL_FACING).getClockWise().getAxis();
    }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction face) {
        return state.getValue(PART) == Part.COGS && face == state.getValue(HORIZONTAL_FACING).getCounterClockWise();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(PART)).get(state.getValue(HORIZONTAL_FACING));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(PART).up > 0 ? Shapes.empty() : super.getCollisionShape(state, level, pos, context);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return state.getValue(PART).up > 0 ? RenderShape.INVISIBLE : super.getRenderShape(state);
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    @Nullable
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == Part.COGS ? IBE.super.newBlockEntity(pos, state) : null;
    }

    @Override
    public Class<AndesiteCentrifugeBlockEntity> getBlockEntityClass() {
        return AndesiteCentrifugeBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends AndesiteCentrifugeBlockEntity> getBlockEntityType() {
        return ModBlockEntityTypes.ANDESITE_CENTRIFUGE.get();
    }

    public enum Part implements StringRepresentable {
        COGS("cogs", 0, 0),
        BODY("body", 1, 0),
        COGS_TOP("cogs_top", 0, 1),
        BODY_MIDDLE("body_middle", 1, 1),
        BODY_TOP("body_top", 1, 2);

        private final String name;
        private final int side;
        private final int up;

        Part(String name, int side, int up) {
            this.name = name;
            this.side = side;
            this.up = up;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }
}

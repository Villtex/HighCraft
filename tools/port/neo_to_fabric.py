#!/usr/bin/env python3
"""Mechanical first pass of the port: NeoForge 1.21.1 sources -> Minecraft 26.4.1 (Mojang names).

Usage: python3 tools/port/neo_to_fabric.py import [subfolder]   copy src/main/java[/de/highcraft/<subfolder>] to
                                                                fabric/wip/java and convert the copies
       python3 tools/port/neo_to_fabric.py convert <file|dir>   convert files in place

Only renames and call patterns that are safe as text and that occur in HighCraft. Everything that needs a decision
(registries, capabilities, events, rendering, NBT -> ValueInput/ValueOutput) is left for the compiler; the skill
port-1211-264 says how each of those is ported. Run it once on fresh copies: "import" refuses to overwrite a file in
wip/java that already exists. Rules were taken from the author's port of SQ Nuclear (1.21.1 -> 26.3, 364 rules, about 55 of
them hit HighCraft) and extended by the 26.4 changes. Check a new rule with javap or tools/port/api_diff.py first.
"""
import re
import shutil
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SRC, WIP = ROOT / 'src/main/java', ROOT / 'fabric/wip/java'

ARGS = r'((?:[^()]|\((?:[^()]|\([^()]*\))*\))*)'  # call arguments with up to two nested levels of parentheses

RULES = [
    # --- moved and renamed classes ---
    (r'\bnet\.minecraft\.resources\.ResourceLocation\b', 'net.minecraft.resources.Identifier'),
    (r'\bResourceLocation\b', 'Identifier'),
    (r'\bnet\.minecraft\.Util\b', 'net.minecraft.util.Util'),
    (r'\bnet\.minecraft\.world\.item\.ArmorMaterial\b', 'net.minecraft.world.item.equipment.ArmorMaterial'),
    (r'\bimport net\.minecraft\.world\.item\.ArmorItem;\n', 'import net.minecraft.world.item.equipment.ArmorType;\n'),
    (r'\bnet\.minecraft\.world\.item\.ArmorItem\.Type\b', 'net.minecraft.world.item.equipment.ArmorType'),
    (r'\bArmorItem\.Type\b', 'ArmorType'),
    (r'\bnet\.minecraft\.world\.item\.UseAnim\b', 'net.minecraft.world.item.ItemUseAnimation'),
    (r'\bUseAnim\b', 'ItemUseAnimation'),
    (r'\bimport net\.minecraft\.world\.level\.block\.state\.properties\.DirectionProperty;',
     'import net.minecraft.world.level.block.state.properties.EnumProperty;\nimport net.minecraft.core.Direction;'),
    (r'\bDirectionProperty\b', 'EnumProperty<Direction>'),
    (r'\bnet\.minecraft\.client\.renderer\.RenderType\b', 'net.minecraft.client.renderer.rendertype.RenderType'),
    (r'(?<![.\w])RenderType\.entityCutoutNoCull\(', 'net.minecraft.client.renderer.rendertype.RenderTypes.entityCutout('),
    (r'(?<![.\w])RenderType\.(?=[a-z]\w*\()(?!create\()', 'net.minecraft.client.renderer.rendertype.RenderTypes.'),
    (r'(?m)^import net\.minecraft\.client\.renderer\.LightTexture;\n', ''),
    (r'\bLightTexture\.(FULL_BRIGHT|FULL_SKY|pack|block|sky)\b', r'net.minecraft.util.LightCoordsUtil.\1'),
    # 26.4: SoundType is gone, block sounds are a data registry
    (r'\bnet\.minecraft\.world\.level\.block\.SoundType\b', 'net.minecraft.world.level.block.sounds.BlockSoundSets'),
    (r'\bSoundType\.(?=[A-Z])', 'BlockSoundSets.'),
    # 26.4: Mth.clamp is gone
    (r'\bMth\.clamp\(', 'Math.clamp('),
    # --- renamed constants ---
    (r'\bMobEffects\.DAMAGE_RESISTANCE\b', 'MobEffects.RESISTANCE'),
    (r'\bMobEffects\.DAMAGE_BOOST\b', 'MobEffects.STRENGTH'),
    (r'\bMobEffects\.MOVEMENT_SPEED\b', 'MobEffects.SPEED'),
    (r'\bMobEffects\.MOVEMENT_SLOWDOWN\b', 'MobEffects.SLOWNESS'),
    (r'\bMobEffects\.DIG_SPEED\b', 'MobEffects.HASTE'),
    (r'\bMobEffects\.DIG_SLOWDOWN\b', 'MobEffects.MINING_FATIGUE'),
    (r'\bMobEffects\.CONFUSION\b', 'MobEffects.NAUSEA'),
    (r'\bPushReaction\.DESTROY\b', 'PushReaction.POPPED'),
    (r'\bPushReaction\.BLOCK\b', 'PushReaction.IMMOVEABLE'),
    # --- interaction results ---
    (r'\bimport net\.minecraft\.world\.InteractionResultHolder;\n', 'import net.minecraft.world.InteractionResult;\n'),
    (r'\bInteractionResultHolder<ItemStack>', 'InteractionResult'),
    (r'\bimport net\.minecraft\.world\.ItemInteractionResult;', 'import net.minecraft.world.InteractionResult;'),
    (r'\bItemInteractionResult\.(?:PASS_TO_DEFAULT_BLOCK_INTERACTION|SKIP_DEFAULT_BLOCK_INTERACTION)\b', 'InteractionResult.TRY_WITH_EMPTY_HAND'),
    (r'\bItemInteractionResult\b', 'InteractionResult'),
    # --- calls ---
    (r'\.isClientSide\b(?!\s*\()', '.isClientSide()'),
    (r'\.serverLevel\(\)', '.level()'),
    (r'(?<=[\w)])\.random\.next', '.getRandom().next'),
    (r'\b((?:server)?[lL]evel|server)\.random\b(?!\s*\()', r'\1.getRandom()'),
    # compiles without this rule, but #dirt no longer contains grass, podzol, mycelium, moss and mud
    (r'\bBlockTags\.DIRT\b', 'BlockTags.SUBSTRATE_OVERWORLD'),
    (r'\bBlockTags\.MUSHROOM_GROW_BLOCK\b', 'BlockTags.OVERRIDES_MUSHROOM_LIGHT_REQUIREMENT'),
    (r'\.getHolderOrThrow\(', '.getOrThrow('),
    (r'\bregistryOrThrow\(', 'lookupOrThrow('),
    (r'\b(BuiltInRegistries\.[A-Z_]+)\.get\((?=\s*(?:Identifier\.|HighCraft\.id\())', r'\1.getValue('),
    (r'\.getParamOrNull\(', '.getOptional('),
    (r'\.noCollission\(\)', '.noCollision()'),
    (r'\.drop\((\w+), (false|true)\)', r'.drop(\1, \2, net.minecraft.util.Prediction.SERVER_ONLY)'),
    (r'\.displayClientMessage\(' + ARGS + r', true\)', r'.sendOverlayMessage(\1)'),
    (r'\.displayClientMessage\(' + ARGS + r', false\)', r'.sendSystemMessage(\1)'),
    (r'\.isSolidRender\(\w+, (?:BlockPos\.ZERO|\w+)\)', '.isSolidRender()'),
    (r'\bBlockEntityType\.Builder\.(?:<\w+>)?of\(([^;]*?), (' + ARGS + r')\)\.build\([^()]*(?:\([^()]*\))?\)',
     r'new BlockEntityType<>(\1, java.util.Set.of(\2))'),
    (r'\bnew DustParticleOptions\(new (?:org\.joml\.)?Vector3f\(([^(),]+), ([^(),]+), ([^(),]+)\), ',
     r'new DustParticleOptions(net.minecraft.util.ARGB.colorFromFloat(1f, \1, \2, \3) & 0xFFFFFF, '),
    (r'\.mulPose\(Axis\.(\w+)\.rotationDegrees\(', r'.rotateDegrees(Axis.\1, ('),  # closing parentheses stay balanced
    (r'\.options\.hideGui\b', '.gui.hud.isHidden()'),
    (r'\n[ \t]*RenderSystem\.(?:enableBlend|disableBlend|defaultBlendFunc|enableDepthTest|disableDepthTest)\(\);(?=\n)', ''),
    # 26.4: Brigadier's own argument types still compile, but crash when a world is loaded
    (r'\bcom\.mojang\.brigadier\.arguments\.(String|Integer|Float|Long)ArgumentType\b', r'net.minecraft.commands.arguments.\1Argument'),
    (r'\b(String|Integer|Float|Long)ArgumentType\.', r'\1Argument.'),
    (r'\.requires\(\w+ -> \w+\.hasPermission\(2\)\)', '.requires(Commands.hasPermission(net.minecraft.commands.CommandPermissionLevels.LEVEL_GAMEMASTERS))'),
    (r'\bnet\.minecraft\.world\.level\.block\.FarmBlock\b', 'net.minecraft.world.level.block.FarmlandBlock'),
    (r'\bFarmBlock\b', 'FarmlandBlock'),
    (r'\bRenderShape\.ENTITYBLOCK_ANIMATED\b', 'RenderShape.INVISIBLE'),
    (r'getInventory\(\)\.items\b', 'getInventory().getNonEquipmentItems()'),
    (r'\.getData\(ModAttachments\.', '.getAttachedOrCreate(ModAttachments.'),
    (r'\.isDay\(\)', '.isBrightOutside()'),
    (r'LivingEntity\.getSlotForHand\((\w+)\)', r'\1'),
    # --- signatures (bodies that use a removed parameter are left for the compiler) ---
    (r'super\.updateShape\((\w+), (\w+), (\w+), (\w+), (\w+), (\w+)\)', r'super.updateShape(\1, \4, tickAccess, \5, \2, \6, \3, random)'),
    (r'(?:public|protected) BlockState updateShape\(BlockState (\w+),\s+Direction (\w+),\s+BlockState (\w+),\s+LevelAccessor (\w+),\s+BlockPos (\w+),\s+BlockPos (\w+)\)',
     r'protected BlockState updateShape(BlockState \1, LevelReader \4, ScheduledTickAccess tickAccess, BlockPos \5, Direction \2, BlockPos \6, BlockState \3, RandomSource random)'),
    (r'\bint getAnalogOutputSignal\(BlockState (\w+),\s*Level (\w+),\s*BlockPos (\w+)\)',
     r'int getAnalogOutputSignal(BlockState \1, Level \2, BlockPos \3, net.minecraft.core.Direction direction)'),
    (r'\bvoid neighborChanged\(BlockState (\w+),\s*Level (\w+),\s*BlockPos (\w+),\s*Block (\w+),\s*BlockPos \w+,\s*boolean (\w+)\)',
     r'void neighborChanged(BlockState \1, Level \2, BlockPos \3, Block \4, net.minecraft.world.level.redstone.Orientation orientation, boolean \5)'),
    # --- GeckoLib 4 -> 5 ---
    (r'\bsoftware\.bernie\.geckolib\.animation\.AnimatableManager\b', 'com.geckolib.animatable.manager.AnimatableManager'),
    (r'\bsoftware\.bernie\.geckolib\.animation\.AnimationState\b', 'com.geckolib.animation.state.AnimationTest'),
    (r'\bAnimationState<', 'AnimationTest<'),
    (r'\bsoftware\.bernie\.geckolib\.animation\.PlayState\b', 'com.geckolib.animation.object.PlayState'),
    (r'\bsoftware\.bernie\.geckolib\.cache\.object\.', 'com.geckolib.cache.model.'),
    (r'\bsoftware\.bernie\.geckolib\.renderer\.GeoRenderer\b', 'com.geckolib.renderer.base.GeoRenderer'),
    (r'\bsoftware\.bernie\.geckolib\.', 'com.geckolib.'),
]

# types the rules introduce: simple name -> import
IMPORTS = {
    'ScheduledTickAccess': 'net.minecraft.world.level.ScheduledTickAccess',
    'RandomSource': 'net.minecraft.util.RandomSource',
    'LevelReader': 'net.minecraft.world.level.LevelReader',
    'TooltipDisplay': 'net.minecraft.world.item.component.TooltipDisplay',
    'Consumer': 'java.util.function.Consumer',
    'InteractionResult': 'net.minecraft.world.InteractionResult',
    'ArmorType': 'net.minecraft.world.item.equipment.ArmorType',
}


def skip_token(text, i):
    """index after the string, char or comment that starts at i, or i if none does"""
    if text[i] in '"\'':
        j = i + 1
        while j < len(text) and text[j] != text[i]:
            j += 2 if text[j] == '\\' else 1
        return j + 1
    if text.startswith('//', i):
        return text.find('\n', i)
    if text.startswith('/*', i):
        return text.find('*/', i) + 2
    return i


def closing(text, i):
    """index after the bracket that closes the one at i"""
    depth = 0
    while i < len(text):
        j = skip_token(text, i)
        if j > i:
            i = j
            continue
        if text[i] in '([{':
            depth += 1
        elif text[i] in ')]}':
            depth -= 1
            if depth == 0:
                return i + 1
        i += 1
    raise ValueError('unbalanced brackets')


def interaction_calls(text):
    """InteractionResult(Holder).sidedSuccess/success/consume/fail/pass(...) -> constants (no client/server split any more)"""
    pattern = re.compile(r'\b(InteractionResult|InteractionResultHolder|ItemInteractionResult)\.(sidedSuccess|success|consume|fail|pass)\(')
    names = {'sidedSuccess': 'SUCCESS', 'success': 'SUCCESS', 'consume': 'CONSUME', 'fail': 'FAIL', 'pass': 'PASS'}
    while (m := pattern.search(text)):
        text = text[:m.start()] + 'InteractionResult.' + names[m.group(2)] + text[closing(text, m.end() - 1):]
    return text


def hover_text(text):
    """Item.appendHoverText(stack, ctx, List tip, flag) -> (stack, ctx, TooltipDisplay, Consumer tip, flag)"""
    sig = re.compile(r'(void appendHoverText\(ItemStack \w+, (?:Item\.)?TooltipContext \w+, )List<Component> (\w+), (TooltipFlag \w+\)\s*)\{')
    pos = 0
    while (m := sig.search(text, pos)):
        tip, end = m.group(2), closing(text, m.end() - 1)
        body = re.sub(r'\b' + tip + r'\.add\(', tip + '.accept(', text[m.end() - 1:end])
        body = re.sub(r'\bsuper\.appendHoverText\((\w+), (\w+), ' + tip + ',', r'super.appendHoverText(\1, \2, display, ' + tip + ',', body)
        head = m.group(1) + 'TooltipDisplay display, Consumer<Component> ' + tip + ', ' + m.group(3)
        text = text[:m.start()] + head + body + text[end:]
        pos = m.start() + len(head)
    return text


def drop_block_codec(text):
    """Block.codec() and simpleCodec are gone"""
    sig = re.compile(r'\n[ \t]*(?:@Override\s*)?(?:public|protected) MapCodec<[^{(]*> codec\(\)\s*\{')
    while (m := sig.search(text)):
        text = text[:m.start()] + text[closing(text, m.end() - 1):]
    return re.sub(r'\n[ \t]*(?:public |private |protected )?static final MapCodec<\w+> CODEC = simpleCodec\([^;]*\);', '', text)


def add_imports(text):
    m = re.search(r'^package [\w.]+;\n', text, re.M)
    missing = [f'import {full};\n' for name, full in IMPORTS.items()
               if re.search(r'(?<![.\w])' + name + r'\b', text) and not re.search(r'^import [\w.]+\.' + name + ';', text, re.M)]
    return text[:m.end()] + '\n' + ''.join(missing) + text[m.end():] if m and missing else text


def drop_unused(text):
    """imports the rules made superfluous"""
    for name, full in (('List', 'java.util.List'), ('MapCodec', 'com.mojang.serialization.MapCodec'), ('Vector3f', 'org.joml.Vector3f')):
        line = f'import {full};\n'
        if line in text and not re.search(r'\b' + name + r'\b', text.replace(line, '')):
            text = text.replace(line, '')
    return text


def dedupe_imports(text):
    seen, out = set(), []
    for line in text.split('\n'):
        if line.startswith('import '):
            if line in seen:
                continue
            seen.add(line)
        out.append(line)
    return '\n'.join(out)


def convert(text):
    text = interaction_calls(text)
    for pattern, repl in RULES:
        text = re.sub(pattern, repl, text)
    return dedupe_imports(add_imports(drop_unused(drop_block_codec(hover_text(text)))))


def main(argv):
    if len(argv) >= 1 and argv[0] == 'import':
        base = SRC / 'de/highcraft' / argv[1] if len(argv) > 1 else SRC
        files = sorted(base.rglob('*.java')) if base.is_dir() else [base]
        done = skipped = 0
        for f in files:
            target = WIP / f.relative_to(SRC)
            if target.exists():
                skipped += 1
                continue
            target.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy(f, target)
            target.write_text(convert(target.read_text(encoding='utf-8')), encoding='utf-8')
            done += 1
        print(f'{done} files imported to {WIP.relative_to(ROOT)}' + (f', {skipped} already there (not touched)' if skipped else ''))
    elif len(argv) == 2 and argv[0] == 'convert':
        p = Path(argv[1])
        changed = 0
        for f in sorted(p.rglob('*.java')) if p.is_dir() else [p]:
            old = f.read_text(encoding='utf-8')
            new = convert(old)
            if new != old:
                f.write_text(new, encoding='utf-8')
                changed += 1
        print(f'{changed} files changed')
    else:
        sys.exit(__doc__)


if __name__ == '__main__':
    main(sys.argv[1:])

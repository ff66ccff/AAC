#!/usr/bin/env python3
"""Verify the CheatBreaker 2026.12.3 mapping table against the shipped class files.

Checks:
  1. every class/member row of mapping/1.8.9/cb_2026_12_3.tsv exists in the old
     (2026.11.0) and new (2026.12.3) CheatBreaker class files with the recorded
     name and descriptor;
  2. CbNames.java carries exactly the table values for both builds;
  3. HookPlan constants and the other CB-aware Java sources only use names that
     appear in the table;
  4. mapping/1.8.9/cb_names.tsv agrees with the table's class rows;
  5. reflection resolves the expected members from the bridge's starting types.

Usage:
  python tools/verify_cb_mapping.py
  python tools/verify_cb_mapping.py --old DIR --new PATCH_ZIP_OR_DIR --strict

The old/new inputs default to the local build machine's CheatBreaker layout
(override with CB_OLD_DIR / CB_NEW_DIR). When no inputs are available the tool reports SKIP and exits
0 unless --strict is passed.
"""
from __future__ import print_function

import argparse
import functools
import os
import re
import sys
import zipfile

TOOLS_DIR = os.path.dirname(os.path.abspath(__file__))
REPO_ROOT = os.path.dirname(TOOLS_DIR)
sys.path.insert(0, TOOLS_DIR)
import cb_remap  # noqa: E402

DEFAULT_TSV = os.path.join(REPO_ROOT, "mapping", "1.8.9", "cb_2026_12_3.tsv")
DEFAULT_CB_NAMES = os.path.join(REPO_ROOT, "mapping", "1.8.9", "cb_names.tsv")

OLD_DIR_DEFAULT = os.environ.get("CB_OLD_DIR", r"E:\personal\Temp\opencode\cb_patch")
NEW_DEFAULT = os.environ.get(
    "CB_NEW_DIR",
    os.path.join(os.environ.get("APPDATA", ""), "CheatBreaker", "downloads",
                 "versions", "1.8.9", "1.8.9.patch"),
)

SOURCES = [
    "modules/aac-agent/src/main/java/dev/aac/agent/HookPlan.java",
    "modules/aac-game/src/main/java/dev/aac/game/CbBridge.java",
    "modules/aac-game/src/main/java/dev/aac/game/CbNames.java",
    "modules/aac-game/src/main/java/dev/aac/game/CoreBridge.java",
    "modules/aac-game/src/main/java/dev/aac/game/OverlayRenderer.java",
    "modules/aac-game/src/main/java/dev/aac/game/NameResolver.java",
]

# logical role in the TSV -> field name in CbNames.java
ROLE_FIELD = {
    "Minecraft": "mcClass",
    "Entity": "entityClass",
    "EntityLivingBase": "livingBaseClass",
    "EntityPlayer": "entityPlayerClass",
    "ItemStack": "itemStackClass",
    "KeyBinding": "keyBindingClass",
    "GameSettings": "settingsClass",
    "AxisAlignedBB": "aabbClass",
    "ItemFood": "itemFoodClass",
    "ItemPotion": "itemPotionClass",
    "PotionEffect": "potionEffectClass",
    "FontRenderer": "fontClass",
    "thePlayer": "fieldPlayer",
    "theWorld": "fieldWorld",
    "currentScreen": "fieldScreen",
    "fps": "fieldFps",
    "gameSettings": "fieldSettings",
    "objectMouseOver": "fieldHitResult",
    "playerController": "fieldController",
    "clickMouse": "methodClickMouse",
    "rightClickMouse": "methodRightClickMouse",
    "runTick": "methodRunTick",
    "runGameLoop": "methodRunGameLoop",
    "posX": "fieldPosX",
    "posY": "fieldPosY",
    "posZ": "fieldPosZ",
    "width": "fieldWidth",
    "serverSprintState": "fieldServerSprintState",
    "C0BPacketEntityAction": "entityActionPacketClass",
    "C07PacketPlayerDigging": "c07PacketClass",
    "C08PacketPlayerBlockPlacement": "c08PacketClass",
    "C03PacketPlayer": "c03PacketClass",
    "C05PacketPlayerLook": "c05PacketClass",
    "curBlockDamageMP": "fieldCurBlockDamage",
    "rotationYaw": "fieldYaw",
    "rotationPitch": "fieldPitch",
    "onGround": "fieldOnGround",
    "dataWatcher": "fieldDataWatcher",
    "isSprinting": "methodIsSprinting",
    "setSprinting": "methodSetSprinting",
    "getName": "methodEntityName",
    "activePotionsMap": "fieldActivePotions",
    "hurtTime": "fieldHurtTime",
    "getHealth": "methodHealth",
    "isOnSameTeam": "methodTeammate",
    "canEntityBeSeen": "methodVisible",
    "swingItem": "methodSwing",
    "jump": "methodJump",
    "inventory": "fieldInventory",
    "usingItem": "methodUsingItem",
    "getFoodStats": "methodFoodStats",
    "spectator": "methodSpectator",
    "openContainer": "fieldOpenContainer",
    "playerContainer": "fieldPlayerContainer",
    "sendChatMessage": "methodChatSend",
    "keyBindAttack": "fieldAttackKey",
    "keyBindUseItem": "fieldUseKey",
    "keyBindForward": "fieldForwardKey",
    "keyBindJump": "fieldJumpKey",
    "keyBindSneak": "fieldSneakKey",
    "physicalKey": "methodPhysicalKey",
    "pressed": "fieldPressed",
    "getKeyCode": "methodKeyCode",
    "currentItem": "fieldCurrentItem",
    "mainInventory": "fieldMainInventory",
    "armorInventory": "fieldArmorInventory",
    "cursor": "fieldCursor",
    "stackSize": "fieldStackSize",
    "damage": "fieldDamage",
    "item": "fieldItem",
    "tag": "fieldTag",
    "getDisplayName": "methodDisplayName",
    "getMaxDamage": "methodMaxDamage",
    "getMaxStackSize": "methodMaxStackSize",
    "getItemDamage": "methodItemDamage",
    "isDamageable": "methodDamageable",
    "getStrVsBlock": "methodGetStrVsBlock",
    "canHarvestBlock": "methodCanHarvestBlock",
    "effectId": "methodEffectId",
    "duration": "methodDuration",
    "amplifier": "methodAmplifier",
    "loadedEntityList": "fieldEntityList",
    "playerEntities": "fieldPlayers",
    "getBlockState": "methodGetBlockState",
    "getCollidingBoundingBoxes": "methodCollidingBoxes",
    "windowClick": "methodWindowClick",
    "entityHit": "fieldEntityHit",
    "typeOfHit": "fieldTypeOfHit",
    "getBlockPos": "methodGetBlockPos",
    "hitTypeBlock": "fieldHitTypeBlock",
    "windowId": "fieldWindowId",
    "getBlock": "methodStateGetBlock",
    "getMaterial": "methodGetMaterial",
    "requiresNoTool": "methodToolNotRequired",
    "getIdFromItem": "methodGetIdFromItem",
    "getEffects": "methodGetEffects",
    "getFoodLevel": "methodFoodLevel",
    "drawString": "methodFontDraw",
    "getStringWidth": "methodFontWidth",
    "fontRenderer": "fieldFont",
    "inGameHasFocus": "fieldInGameHasFocus",
    "NetworkManager": "networkManagerClass",
    "NetHandlerPlayClient": "netHandlerClass",
    "S02PacketChat": "chatPacketClass",
    "Packet": "packetClass",
    "RenderManager": "renderManagerClass",
    "BlockRendererDispatcher": "blockRendererDispatcherClass",
    "Vec3i": "vec3iClass",
    "NetworkPlayerInfo": "networkPlayerInfoClass",
    "networkManager": "fieldNetManager",
    "sendPacket": "methodNetSendPacket",
    "isChannelOpen": "methodNetIsOpen",
    "getNetHandler": "methodGetNetHandler",
    "handleChat": "methodHandleChat",
    "getChatComponent": "methodChatGetComponent",
    "chatComponent": "fieldChatComponent",
    "getUnformattedText": "methodChatUnformatted",
    "doRenderEntity": "methodDoRenderEntity",
    "renderBlock": "methodRenderBlock",
    "renderWorldPass": "methodRenderWorldPass",
    "getX": "methodBlockPosX",
    "getY": "methodBlockPosY",
    "getZ": "methodBlockPosZ",
    "getUnlocalizedName": "methodBlockUnlocalizedName",
    "ticksExisted": "fieldTicksExisted",
    "playerInfoMap": "fieldPlayerInfoMap",
    "getResponseTime": "methodGetResponseTime",
    "EntityItem": "entityItemClass",
    "RegistryNamespaced": "registryNamespacedClass",
    "TileEntity": "tileEntityClass",
    "TileEntityChest": "tileEntityChestClass",
    "TileEntityEnderChest": "tileEntityEnderChestClass",
    "TileEntityFurnace": "tileEntityFurnaceClass",
    "TileEntityHopper": "tileEntityHopperClass",
    "TileEntityDispenser": "tileEntityDispenserClass",
    "TileEntityDropper": "tileEntityDropperClass",
    "TileEntityBrewingStand": "tileEntityBrewingStandClass",
    "TileEntityBeacon": "tileEntityBeaconClass",
    "EntityArrow": "entityArrowClass",
    "EntityThrowable": "entityThrowableClass",
    "EntityEnderPearl": "entityEnderPearlClass",
    "EntitySnowball": "entitySnowballClass",
    "EntityEgg": "entityEggClass",
    "Scoreboard": "scoreboardClass",
    "ScoreObjective": "scoreObjectiveClass",
    "Score": "scoreClass",
    "getEntityItem": "methodGetEntityItem",
    "getItem": "methodGetItem",
    "itemRegistry": "fieldItemRegistry",
    "getNameForObject": "methodRegistryName",
    "tileEntityPos": "fieldTileEntityPos",
    "loadedTileEntityList": "fieldLoadedTileEntities",
    "worldScoreboard": "fieldWorldScoreboard",
    "getObjectiveInDisplaySlot": "methodGetObjectiveInDisplaySlot",
    "getSortedScores": "methodGetSortedScores",
    "getObjectiveDisplayName": "methodObjectiveDisplayName",
    "getScorePlayerName": "methodScorePlayerName",
    "getScorePoints": "methodScorePoints",
    "motionX": "fieldMotionX",
    "motionY": "fieldMotionY",
    "motionZ": "fieldMotionZ",
    "fallDistance": "fieldFallDistance",
    "height": "fieldHeight",
    "isInvisible": "methodIsInvisible",
    "attackEntity": "methodAttackEntity",
    "getWorldTime": "methodGetWorldTime",
    "setWorldTime": "methodSetWorldTime",
    "setRainStrength": "methodSetRainStrength",
    "setThunderStrength": "methodSetThunderStrength",
    "EntityFireball": "entityFireballClass",
    "unPressAllKeys": "methodUnPressAllKeys",
    "GuiMainMenu": "mainMenuClass",
    "gammaSetting": "fieldGammaSetting",
    "ItemBlock": "blockItemClass",
    "isHittingBlock": "fieldIsHittingBlock",
    "leftClickCounter": "fieldLeftClickCounter",
    "rightClickDelayTimer": "fieldRightClickDelayTimer",
    "blockHitDelay": "fieldBlockHitDelay",
    "timer": "fieldTimer",
    "timerSpeed": "fieldTimerSpeed",
    "ResourceLocation": "resourceLocationClass",
    "DynamicTexture": "dynamicTextureClass",
    "TextureManager": "textureManagerClass",
    "locationCape": "fieldLocationCape",
    "getTextureManager": "methodGetTextureManager",
    "loadTexture": "methodLoadTexture",
    "EntityOtherPlayerMP": "entityOtherPlayerClass",
    "renderViewEntity": "fieldRenderViewEntity",
    "prevPosX": "fieldPrevPosX",
    "prevPosY": "fieldPrevPosY",
    "prevPosZ": "fieldPrevPosZ",
    "prevRotationYaw": "fieldPrevRotationYaw",
    "prevRotationPitch": "fieldPrevRotationPitch",
    "mouseSensitivity": "fieldMouseSensitivity",
}


class Store(object):
    """Reads .class files from a directory or a zip/jar archive."""

    def __init__(self, path):
        self.path = path
        self.zip = None
        self.files = {}
        if os.path.isdir(path):
            for fn in os.listdir(path):
                if fn.endswith(".class"):
                    self.files[fn[:-6]] = os.path.join(path, fn)
        elif os.path.isfile(path):
            self.zip = zipfile.ZipFile(path)
            for name in self.zip.namelist():
                if name.endswith(".class"):
                    base = name.rsplit("/", 1)[-1][:-6]
                    self.files.setdefault(base, name)
        else:
            raise IOError("not found: %s" % path)

    def has(self, simple_name):
        return simple_name in self.files

    @functools.lru_cache(maxsize=80)
    def load(self, simple_name):
        entry = self.files[simple_name]
        if self.zip is not None:
            return cb_remap.parse_class(self.zip.read(entry))
        with open(entry, "rb") as f:
            return cb_remap.parse_class(f.read())


def read_tsv(path):
    rows = []
    with open(path, "r", encoding="utf-8") as f:
        header = f.readline().rstrip("\n").split("\t")
        for lineno, line in enumerate(f, 2):
            line = line.rstrip("\n")
            if not line:
                continue
            parts = line.split("\t")
            if len(parts) != len(header):
                raise ValueError("line %d: %d columns, expected %d" % (lineno, len(parts), len(header)))
            rows.append(dict(zip(header, parts)))
    return rows


def check_rows(rows, old, new):
    errors = []
    for r in rows:
        role = r["role"]
        kind = r["kind"]
        if kind == "class":
            if not old.has(r["old_name"]):
                errors.append("old class missing for %s: %s" % (role, r["old_name"]))
                continue
            if not new.has(r["new_name"]):
                errors.append("new class missing for %s: %s" % (role, r["new_name"]))
            continue
        if kind not in ("field", "method"):
            errors.append("unknown kind %r for %s" % (kind, role))
            continue
        for side, store, owner_key, name_key, desc_key in (
                ("old", old, "old_owner", "old_name", "old_desc"),
                ("new", new, "new_owner", "new_name", "new_desc")):
            owner = r[owner_key]
            name = r[name_key]
            desc = r[desc_key]
            if not store.has(owner):
                errors.append("%s owner class missing for %s: %s" % (side, role, owner))
                continue
            cls = store.load(owner)
            members = cls["fields"] if kind == "field" else cls["methods"]
            if not any(m["name"] == name and m["desc"] == desc for m in members):
                errors.append("%s member missing for %s: %s.%s%s" % (side, role, owner, name, desc))
    return errors


def parse_cb_names_arrays(path):
    with open(path, encoding="utf-8") as source:
        text = source.read()
    # Array comments can agree with the TSV even when the constructor reads a wrong slot.
    slots = re.findall(r'this\.(\w+)\s*=\s*v\[(\d+)\];', text)
    if len(dict(slots)) != len(slots) or sorted(int(i) for _, i in slots) != list(range(len(slots))):
        raise ValueError("duplicate or missing CbNames constructor slot")
    result = {}
    for build, start_marker in (("2026_11_0", "V_2026_11_0 = new CbNames"),
                               ("2026_12_3", "V_2026_12_3 = new CbNames")):
        idx = text.find(start_marker)
        if idx < 0:
            raise ValueError("missing %s in CbNames.java" % start_marker)
        end = text.find("});", idx)
        block = text[idx:end]
        array = re.findall(r'"([^"]+)"', re.sub(r'//.*', '', block))
        if len(array) != len(slots):
            raise ValueError("CbNames %s has %d names for %d slots" % (build, len(array), len(slots)))
        values = {field: array[int(i)] for field, i in slots}
        constant = re.search(r'\bMC_' + build + r'\s*=\s*"([^"]+)"', text)
        if not constant or constant.group(1) != values.get("mcClass"):
            raise ValueError("CbNames MC_%s disagrees with mcClass" % build)
        result[build] = values
    return result


def check_cb_names(rows, path):
    errors = []
    try:
        arrays = parse_cb_names_arrays(path)
    except ValueError as exc:
        return [str(exc)]
    expected = {"2026_11_0": {}, "2026_12_3": {}}
    for r in rows:
        field = ROLE_FIELD.get(r["role"])
        if not field:
            continue
        expected["2026_11_0"][field] = r["old_name"]
        expected["2026_12_3"][field] = r["new_name"]
    for build in ("2026_11_0", "2026_12_3"):
        got = arrays[build]
        for field, value in expected[build].items():
            if field not in got:
                errors.append("CbNames %s missing field %s" % (build, field))
            elif got[field] != value:
                errors.append("CbNames %s %s = %s, expected %s" % (build, field, got[field], value))
        for field in got:
            if field not in expected[build]:
                errors.append("CbNames %s has unexpected field %s" % (build, field))
    return errors


def check_sources(rows, names_path):
    errors = []
    known = set()
    for r in rows:
        known.add(r["old_name"])
        known.add(r["new_name"])
    for rel in SOURCES:
        path = os.path.join(REPO_ROOT, rel)
        if not os.path.isfile(path):
            errors.append("source missing: %s" % rel)
            continue
        text = open(path, "r", encoding="utf-8").read()
        for lit in sorted(set(re.findall(r'"([Il]{8,})"', text))):
            if lit not in known:
                errors.append("%s uses literal not in CB mapping: %s" % (rel, lit))
        if rel.endswith("CoreBridge.java"):
            if "isCheatBreakerClass" not in text:
                errors.append("CoreBridge.java must route CB classes via CbNames.isCheatBreakerClass")
    # HookPlan constants must equal the table rows.
    hook = open(os.path.join(REPO_ROOT, SOURCES[0]), "r", encoding="utf-8").read()
    consts = dict(re.findall(r'public static final String (CB_\w+) = "([^"]+)"', hook))
    by_role = {r["role"]: r for r in rows}
    expect = {
        "CB_MC_CLASS": by_role["Minecraft"]["old_name"],
        "CB_MC_CLASS_2026_12_3": by_role["Minecraft"]["new_name"],
        "CB_MC_RUN_TICK": by_role["runTick"]["old_name"],
        "CB_MC_RUN_TICK_2026_12_3": by_role["runTick"]["new_name"],
        "CB_MC_RUN_GAME_LOOP": by_role["runGameLoop"]["old_name"],
        "CB_MC_RUN_GAME_LOOP_2026_12_3": by_role["runGameLoop"]["new_name"],
        "CB_MC_UPDATE_DISPLAY": by_role["updateDisplay"]["old_name"],
        "CB_MC_UPDATE_DISPLAY_2026_12_3": by_role["updateDisplay"]["new_name"],
        "CB_MC_SET_INGAME_FOCUS": by_role["setIngameFocus"]["old_name"],
        "CB_MC_SET_INGAME_FOCUS_2026_12_3": by_role["setIngameFocus"]["new_name"],
        "CB_CHAT_CLASS_2026_12_3": by_role["sendChatMessage"]["new_owner"],
        "CB_CHAT_SEND_2026_12_3": by_role["sendChatMessage"]["new_name"],
        "CB_NETWORK_CLASS": by_role["NetworkManager"]["old_name"],
        "CB_NETWORK_SEND": by_role["sendPacket"]["old_name"],
        "CB_NETWORK_SEND_DESC": by_role["sendPacket"]["old_desc"],
        "CB_NETWORK_HANDLER_CLASS": by_role["NetHandlerPlayClient"]["old_name"],
        "CB_HANDLE_CHAT": by_role["handleChat"]["old_name"],
        "CB_HANDLE_CHAT_DESC": by_role["handleChat"]["old_desc"],
        "CB_NETWORK_CLASS_2026_12_3": by_role["NetworkManager"]["new_name"],
        "CB_NETWORK_SEND_2026_12_3": by_role["sendPacket"]["new_name"],
        "CB_NETWORK_SEND_DESC_2026_12_3": by_role["sendPacket"]["new_desc"],
        "CB_NETWORK_HANDLER_CLASS_2026_12_3": by_role["NetHandlerPlayClient"]["new_name"],
        "CB_HANDLE_CHAT_2026_12_3": by_role["handleChat"]["new_name"],
        "CB_HANDLE_CHAT_DESC_2026_12_3": by_role["handleChat"]["new_desc"],
        "CB_RENDER_BLOCK_CLASS": by_role["BlockRendererDispatcher"]["old_name"],
        "CB_RENDER_BLOCK_METHOD": by_role["renderBlock"]["old_name"],
        "CB_RENDER_BLOCK_DESC": by_role["renderBlock"]["old_desc"],
        "CB_RENDER_ENTITY_CLASS": by_role["RenderManager"]["old_name"],
        "CB_RENDER_ENTITY_METHOD": by_role["doRenderEntity"]["old_name"],
        "CB_RENDER_ENTITY_DESC": by_role["doRenderEntity"]["old_desc"],
        "CB_WORLD_PASS_CLASS": by_role["EntityRenderer"]["old_name"],
        "CB_WORLD_PASS_METHOD": by_role["renderWorldPass"]["old_name"],
        "CB_WORLD_PASS_DESC": by_role["renderWorldPass"]["old_desc"],
        "CB_RENDER_BLOCK_CLASS_2026_12_3": by_role["BlockRendererDispatcher"]["new_name"],
        "CB_RENDER_BLOCK_METHOD_2026_12_3": by_role["renderBlock"]["new_name"],
        "CB_RENDER_BLOCK_DESC_2026_12_3": by_role["renderBlock"]["new_desc"],
        "CB_RENDER_ENTITY_CLASS_2026_12_3": by_role["RenderManager"]["new_name"],
        "CB_RENDER_ENTITY_METHOD_2026_12_3": by_role["doRenderEntity"]["new_name"],
        "CB_RENDER_ENTITY_DESC_2026_12_3": by_role["doRenderEntity"]["new_desc"],
        "CB_WORLD_PASS_CLASS_2026_12_3": by_role["EntityRenderer"]["new_name"],
        "CB_WORLD_PASS_METHOD_2026_12_3": by_role["renderWorldPass"]["new_name"],
        "CB_WORLD_PASS_DESC_2026_12_3": by_role["renderWorldPass"]["new_desc"],
    }
    for name, value in expect.items():
        if consts.get(name) != value:
            errors.append("HookPlan.%s = %r, expected %r" % (name, consts.get(name), value))
    # cb_names.tsv class rows must match the table.
    if os.path.isfile(names_path):
        names = {}
        for line in open(names_path, "r", encoding="utf-8"):
            if line.startswith("C\t"):
                p = line.rstrip("\n").split("\t")
                names[p[1]] = p[2]
        for mcp, role in (("net/minecraft/client/Minecraft", "Minecraft"),
                          ("net/minecraft/client/renderer/EntityRenderer", "EntityRenderer")):
            if names.get(mcp) != by_role[role]["new_name"]:
                errors.append("cb_names.tsv %s = %r, expected %r" % (
                    mcp, names.get(mcp), by_role[role]["new_name"]))
    return errors


def main(argv=None):
    ap = argparse.ArgumentParser(description="Verify the CB 2026.12.3 mapping table.")
    ap.add_argument("--tsv", default=DEFAULT_TSV)
    ap.add_argument("--old", default=OLD_DIR_DEFAULT)
    ap.add_argument("--new", default=NEW_DEFAULT)
    ap.add_argument("--names", default=DEFAULT_CB_NAMES)
    ap.add_argument("--strict", action="store_true", help="fail instead of SKIP when inputs are missing")
    args = ap.parse_args(argv)

    rows = read_tsv(args.tsv)
    errors = []
    errors.extend(check_sources(rows, args.names))
    errors.extend(check_cb_names(rows, os.path.join(REPO_ROOT, SOURCES[2])))

    have_old = os.path.exists(args.old)
    have_new = os.path.exists(args.new)
    if not (have_old and have_new):
        print("SKIP class-file verification: old=%s (%s) new=%s (%s)" % (
            args.old, "found" if have_old else "missing",
            args.new, "found" if have_new else "missing"))
        if args.strict:
            errors.append("class files unavailable (--strict)")
        if errors:
            for e in errors:
                print("FAIL: " + e)
            return 1
        print("table rows: %d (source checks PASS)" % len(rows))
        return 0

    old = Store(args.old)
    new = Store(args.new)
    errors.extend(check_rows(rows, old, new))
    if errors:
        for e in errors:
            print("FAIL: " + e)
        print("FAIL: %d error(s)" % len(errors))
        return 1
    classes = sum(1 for r in rows if r["kind"] == "class")
    members = len(rows) - classes
    print("PASS: %d mapping rows (%d classes, %d members) verified against old and new CB classes"
          % (len(rows), classes, members))
    return 0


if __name__ == "__main__":
    sys.exit(main())

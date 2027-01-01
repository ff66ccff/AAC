package dev.aac.agent;

import dev.aac.api.Environment;
import dev.aac.api.McVersion;
import dev.aac.api.Namespace;
import dev.aac.mapping.MappingTable;
import dev.aac.mapping.Mappings;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns the abstract "which client and namespace is this" decision into concrete runtime
 * class and method names for 1.8.9. New versions/clients add a branch here; the bytecode
 * patcher and hooks do not change.
 */
public final class HookPlan {
    public static final class Target {
        public final String owner;
        public final String method;
        public final String descriptor;
        public final HookSpec.Point point;
        public final String hook;
        public final int argumentSlot;

        Target(String owner, String method, String descriptor, HookSpec.Point point, String hook) {
            this(owner, method, descriptor, point, hook, 0);
        }

        Target(String owner, String method, String descriptor, HookSpec.Point point, String hook, int argumentSlot) {
            this.owner = owner;
            this.method = method;
            this.descriptor = descriptor;
            this.point = point;
            this.hook = hook;
            this.argumentSlot = argumentSlot;
        }

        public String key() {
            return owner + "#" + method + descriptor + "@" + point;
        }

        private Target withHook(String hook, int argumentSlot) {
            return new Target(owner, method, descriptor, point, hook, argumentSlot);
        }

        private Target beforeReturn(String hook) {
            return new Target(owner, method, descriptor, HookSpec.Point.BEFORE_RETURN, hook, argumentSlot);
        }

        public String toString() {
            return key() + " -> " + hook;
        }
    }

    private HookPlan() {}

    /** Is the running client one of the environments we can inject into for 1.8.9? */
    public static Environment detectEnvironment(List<String> loadedClassNames) {
        boolean lunar = false, cb = false, forge = false, optifine = false;
        for (String n : loadedClassNames) {
            if (n.startsWith("com.moonsworth.lunar.")) lunar = true;
            else if (n.equals("Start") || n.startsWith("com.cheatbreaker.")
                    || n.equals("IlIIIlIlIllIllIllIIllIlIl") || n.equals("IllllIIIIIlIllllIIIlIlIll")) cb = true;
            else if (n.startsWith("net.minecraftforge.") || n.startsWith("cpw.mods.fml.")) forge = true;
            else if (n.startsWith("optifine.") || n.startsWith("Config")) optifine = true;
        }
        if (lunar) return Environment.LUNAR;
        if (cb) return Environment.CHEATBREAKER;
        if (forge) return Environment.FORGE;
        if (optifine) return Environment.OPTIFINE;
        return Environment.VANILLA;
    }

    /**
     * Builds the 1.8.9 client tick hooks for the vanilla / Forge / OptiFine namespaces.
     * {@code namespace} is SRG (Forge runtime) or OBF (vanilla/OptiFine jars).
     */
    public static List<Target> vanilla1889(Namespace namespace) {
        MappingTable t = namespace == Namespace.SRG ? Mappings.forSrg("1.8.9") : Mappings.forObf("1.8.9");
        if (namespace == Namespace.SRG) {
            // Forge deobfuscates class names (net.minecraft.client.Minecraft) and SRG-renames members.
            String method = t.methodName("net/minecraft/client/Minecraft", "runTick", "()V");
            List<Target> out = new ArrayList<>();
            if (method != null) out.add(new Target("net/minecraft/client/Minecraft", method, "()V", HookSpec.Point.ENTRY, Hooks.CLIENT_TICK));
            Target focus = noArgTarget(namespace, "net/minecraft/client/Minecraft", "setIngameFocus", Hooks.FOCUS_CANCEL, t);
            if (focus != null) out.add(focus);
            String renderer = "net/minecraft/client/renderer/EntityRenderer";
            String getMouseOver = t.methodName(renderer, "getMouseOver", "(F)V");
            if (getMouseOver != null) {
                out.add(new Target(renderer, getMouseOver, "(F)V", HookSpec.Point.BEFORE_RETURN, Hooks.MOUSE_OVER_RETURN));
            }
            Target moveInput = moveInputTarget(namespace, t);
            if (moveInput != null) out.add(moveInput);
            return out;
        }
        List<Target> out = new ArrayList<>(fromMapping("net/minecraft/client/Minecraft", "runTick", "()V",
                HookSpec.Point.ENTRY, Hooks.CLIENT_TICK, t));
        Target focus = noArgTarget(namespace, "net/minecraft/client/Minecraft", "setIngameFocus", Hooks.FOCUS_CANCEL, t);
        if (focus != null) out.add(focus);
        String renderer = t.className("net/minecraft/client/renderer/EntityRenderer");
        String getMouseOver = t.methodName("net/minecraft/client/renderer/EntityRenderer", "getMouseOver", "(F)V");
        if (renderer != null && getMouseOver != null) {
            out.add(new Target(renderer, getMouseOver, "(F)V", HookSpec.Point.BEFORE_RETURN, Hooks.MOUSE_OVER_RETURN));
        }
        Target moveInput = moveInputTarget(namespace, t);
        if (moveInput != null) out.add(moveInput);
        return out;
    }

    /** MovementInputFromOptions#updatePlayerMoveState()V return hook in the given namespace. */
    private static Target moveInputTarget(Namespace namespace, MappingTable table) {
        String owner = "net/minecraft/util/MovementInputFromOptions";
        String method;
        if (namespace == Namespace.NAMED) {
            method = "updatePlayerMoveState";
        } else {
            if (namespace == Namespace.OBF) owner = table.className(owner);
            method = table.methodName("net/minecraft/util/MovementInputFromOptions",
                    "updatePlayerMoveState", "()V");
        }
        if (owner == null || method == null) return null;
        return new Target(owner, method, "()V", HookSpec.Point.BEFORE_RETURN, Hooks.MOVE_INPUT_RETURN);
    }

    /** Outgoing player chat entry for vanilla/Forge 1.8.9. */
    public static List<Target> chat1889(Namespace namespace) {
        MappingTable t = namespace == Namespace.SRG ? Mappings.forSrg("1.8.9") : Mappings.forObf("1.8.9");
        String owner = namespace == Namespace.SRG
                ? "net/minecraft/client/entity/EntityPlayerSP"
                : t.className("net/minecraft/client/entity/EntityPlayerSP");
        String method = t.methodName("net/minecraft/client/entity/EntityPlayerSP", "sendChatMessage", "(Ljava/lang/String;)V");
        List<Target> out = new ArrayList<>();
        if (owner != null && method != null) {
            out.add(new Target(owner, method, "(Ljava/lang/String;)V", HookSpec.Point.ENTRY, "chatSend"));
        }
        return out;
    }

    /** 1.8.9 hooks for Lunar Client (Minecraft has official names inside Lunar's loader). */
    public static List<Target> lunar1889() {
        List<Target> out = new ArrayList<>();
        out.add(new Target("net/minecraft/client/Minecraft", "runTick", "()V", HookSpec.Point.ENTRY, Hooks.CLIENT_TICK));
        out.add(new Target("net/minecraft/client/Minecraft", "setIngameFocus", "()V",
                HookSpec.Point.ENTRY, Hooks.FOCUS_CANCEL));
        out.add(new Target("net/minecraft/client/renderer/EntityRenderer", "getMouseOver", "(F)V",
                HookSpec.Point.BEFORE_RETURN, Hooks.MOUSE_OVER_RETURN));
        out.add(new Target("net/minecraft/util/MovementInputFromOptions", "updatePlayerMoveState", "()V",
                HookSpec.Point.BEFORE_RETURN, Hooks.MOVE_INPUT_RETURN));
        MappingTable srg = Mappings.forSrg("1.8.9");
        String gui = srg.className("net/minecraft/client/gui/GuiScreen");
        String input = srg.methodName("net/minecraft/client/gui/GuiScreen", "handleInput", "()V");
        if (gui != null && input != null) out.add(new Target(gui, input, "()V", HookSpec.Point.ENTRY, Hooks.GUI_INPUT));
        return out;
    }

    /** CheatBreaker 1.8.9 (build 2026.11.0) obfuscated Minecraft class. */
    public static final String CB_MC_CLASS = "IlIIIlIlIllIllIllIIllIlIl";
    /** CheatBreaker's {@code Minecraft#runTick()V}: called once per 20 Hz client tick by the game loop. */
    public static final String CB_MC_RUN_TICK = "IlIIlIllIlIIIlIlIlllllIlI";
    /** CheatBreaker's {@code Minecraft#runGameLoop()V}: called once per rendered frame. */
    public static final String CB_MC_RUN_GAME_LOOP = "IlIIlIIIllIIIlIllIIllIIlI";
    /** updateDisplay(): called after world/GUI rendering, immediately before Display.update(). */
    public static final String CB_MC_UPDATE_DISPLAY = "IlIIIlIllIlIlIlIlIIIIIIll";

    /** CheatBreaker 1.8.9 (build 2026.12.3) obfuscated Minecraft class. */
    public static final String CB_MC_CLASS_2026_12_3 = "IllllIIIIIlIllllIIIlIlIll";
    /** CheatBreaker 2026.12.3 {@code Minecraft#runTick()V}. */
    public static final String CB_MC_RUN_TICK_2026_12_3 = "IlIlIlIlIIllIllIlIlllIIll";
    /** CheatBreaker 2026.12.3 {@code Minecraft#runGameLoop()V}. */
    public static final String CB_MC_RUN_GAME_LOOP_2026_12_3 = "IlllIIllIIIlIllllIlllIlIl";
    /** updateDisplay() for 2026.12.3 (same role: Display.update() caller). */
    public static final String CB_MC_UPDATE_DISPLAY_2026_12_3 = "IllllIllIIlIIlIIlllIIIIIl";
    /** setIngameFocus() re-grabs the cursor on the first mouse click when currentScreen is null. */
    public static final String CB_MC_SET_INGAME_FOCUS = "IlIIIIIIIllIllIIIllIIlIll";
    public static final String CB_MC_SET_INGAME_FOCUS_2026_12_3 = "IlIlllllIlIIIllIlIIIIlIIl";
    /** CheatBreaker 2026.12.3 chat send entry (EntityPlayerSP base). */
    public static final String CB_CHAT_CLASS_2026_12_3 = "IllllIllllIlIllIIIIlIlIIl";
    public static final String CB_CHAT_SEND_2026_12_3 = "IllllIllIIIlIlIIllllIIllI";

    /** CheatBreaker 2026.11.0 network hooks (NetworkManager.sendPacket / NetHandlerPlayClient.handleChat). */
    public static final String CB_NETWORK_CLASS = "IlllIllllIlllllIIIlllIIlI";
    public static final String CB_NETWORK_SEND = "IlIIIlIllIlIlIlIlIIIIIIll";
    public static final String CB_NETWORK_SEND_DESC = "(LIllllllIIlIllIIIIlIlIIllI;)V";
    public static final String CB_NETWORK_HANDLER_CLASS = "IlIllIIIIIIlIIIIIIIIlllIl";
    public static final String CB_HANDLE_CHAT = "IlIIIlIllIlIlIlIlIIIIIIll";
    public static final String CB_HANDLE_CHAT_DESC = "(LIlIIIlIlIIIIlllllIllllIlI;)V";
    /** CheatBreaker 2026.12.3 network hooks. */
    public static final String CB_NETWORK_CLASS_2026_12_3 = "IlllIIIlIIIlIIIllllIIIIlI";
    public static final String CB_NETWORK_SEND_2026_12_3 = "IlIIIllllIIlIlIllIllllIII";
    public static final String CB_NETWORK_SEND_DESC_2026_12_3 = "(LIlIIlIIlIIIlIIIIIIlllllII;)V";
    public static final String CB_NETWORK_HANDLER_CLASS_2026_12_3 = "IlIIIllIIlllIIIIIIIllIllI";
    public static final String CB_HANDLE_CHAT_2026_12_3 = "IlIIIllllIIlIlIllIllllIII";
    public static final String CB_HANDLE_CHAT_DESC_2026_12_3 = "(LIlllIllIlllIllIIIIlllIIIl;)V";

    /** CheatBreaker 2026.11.0 world render hooks. */
    public static final String CB_RENDER_BLOCK_CLASS = "IlIIlllIIlIIIlIlIlIlIlIll";
    public static final String CB_RENDER_BLOCK_METHOD = "IlIIIlIllIlIlIlIlIIIIIIll";
    public static final String CB_RENDER_BLOCK_DESC = "(LIlllIIllIIlIllIIlIllIlIlI;LIlllIIIIllIIllIIIIllllllI;LIlIlIIllIIllIlllllIllllIl;LIlIIIlllIIlIIllIllIIIIIIl;)Z";
    public static final String CB_RENDER_ENTITY_CLASS = "IllIlllIlIlllIllIlIIllIll";
    public static final String CB_RENDER_ENTITY_METHOD = "IlIIIlIllIlIlIlIlIIIIIIll";
    public static final String CB_RENDER_ENTITY_DESC = "(LIllIllIIllllIllIIlIllllIl;DDDFFZ)Z";
    public static final String CB_WORLD_PASS_CLASS = "IllllIIIIlIIIlIlIlIlllIIl";
    public static final String CB_WORLD_PASS_METHOD = "IlIIIlIllIlIlIlIlIIIIIIll";
    public static final String CB_WORLD_PASS_DESC = "(IFJ)V";
    /** CheatBreaker 2026.12.3 world render hooks. */
    public static final String CB_RENDER_BLOCK_CLASS_2026_12_3 = "IllIllIllIIIlIlIlIIIllIIl";
    public static final String CB_RENDER_BLOCK_METHOD_2026_12_3 = "IlIIIllllIIlIlIllIllllIII";
    public static final String CB_RENDER_BLOCK_DESC_2026_12_3 = "(LIlIIIllIIllIIllllIlIlllIl;LIllllIIlIllIllllIlllIlIlI;LIllllIIllIlIllIIIIllIIIll;LIllIIlllIIIIlIIIIlIlIllII;)Z";
    public static final String CB_RENDER_ENTITY_CLASS_2026_12_3 = "IlIlIllIlIIIlIIIIIlllIlIl";
    public static final String CB_RENDER_ENTITY_METHOD_2026_12_3 = "IlIIIllllIIlIlIllIllllIII";
    public static final String CB_RENDER_ENTITY_DESC_2026_12_3 = "(LIlIIIlIllIlllllIlIllIIlIl;DDDFFZ)Z";
    public static final String CB_WORLD_PASS_CLASS_2026_12_3 = "IlllIlllllIlIIlllIIllIIll";
    public static final String CB_WORLD_PASS_METHOD_2026_12_3 = "IlIIIllllIIlIlIllIllllIII";
    public static final String CB_WORLD_PASS_DESC_2026_12_3 = "(IFJ)V";

    /**
     * 1.8.9 HUD overlay hook: {@code GuiIngame#renderGameOverlay(float)}. The hook receives the
     * GuiIngame instance (whose {@code mc} field leads back to Minecraft). Works for every
     * namespace: OBF (avo#a), SRG (func_175180_a) and NAMED (Lunar, renderGameOverlay).
     */
    public static List<Target> overlay1889(Namespace namespace) {
        List<Target> out = new ArrayList<>();
        String owner;
        String method;
        if (namespace == Namespace.NAMED) {
            owner = "net/minecraft/client/gui/GuiIngame";
            method = "renderGameOverlay";
        } else if (namespace == Namespace.SRG) {
            // Forge deobfuscates class names but renames members to SRG.
            MappingTable t = Mappings.forSrg("1.8.9");
            owner = "net/minecraft/client/gui/GuiIngame";
            method = t.methodName("net/minecraft/client/gui/GuiIngame", "renderGameOverlay", "(F)V");
        } else {
            MappingTable t = Mappings.forObf("1.8.9");
            owner = t.className("net/minecraft/client/gui/GuiIngame");
            method = t.methodName("net/minecraft/client/gui/GuiIngame", "renderGameOverlay", "(F)V");
        }
        if (owner != null && method != null) {
            out.add(new Target(owner, method, "(F)V", HookSpec.Point.ENTRY, Hooks.GUI_RENDER));
        }
        return out;
    }

    /**
     * 1.8.9 GUI screen draw hook: {@code GuiScreen#drawScreen(int, int, float)}. Used by the
     * overlay renderer to resolve its GL/font handles and draw the HUD over menu screens; the
     * receiver is any GuiScreen subclass (GuiMainMenu, inventory, chat, ...). The hook reads
     * the screen's {@code mc} field by type, so it does not depend on which screen it is.
     */
    public static List<Target> guiScreenDraw1889(Namespace namespace) {
        return named1889(namespace, "net/minecraft/client/gui/GuiScreen", "drawScreen", "(IIF)V", Hooks.GUI_RENDER);
    }

    /** World renderer hooks for 1.8.9 vanilla, Forge and named runtimes. */
    public static List<Target> worldRender1889(Namespace namespace) {
        List<Target> out = new ArrayList<>();
        Target block = entryTarget(namespace,
                "net/minecraft/client/renderer/BlockRendererDispatcher", "renderBlock",
                "(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/util/BlockPos;Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/client/renderer/WorldRenderer;)Z",
                "(Lalz;Lcj;Ladq;Lbfd;)Z", Hooks.RENDER_BLOCK);
        if (block != null) {
            out.add(block);
            out.add(block.withHook(Hooks.RENDER_BLOCK_POS, 2));
            out.add(block.withHook(Hooks.RENDER_BLOCK_CANCEL, 1));
        }
        Target entity = entryTarget(namespace,
                "net/minecraft/client/renderer/entity/RenderManager", "doRenderEntity",
                "(Lnet/minecraft/entity/Entity;DDDFFZ)Z",
                "(Lpk;DDDFFZ)Z", Hooks.RENDER_ENTITY);
        if (entity != null) {
            out.add(entity);
            out.add(entity.beforeReturn(Hooks.RENDER_ENTITY_RETURN));
        }
        // 3D world pass: receiver slot 0 (EntityRenderer instance); partialTicks is read via the bridge.
        Target world = entryTarget(namespace, "net/minecraft/client/renderer/EntityRenderer", "renderWorldPass",
                "(IFJ)V", "(IFJ)V", Hooks.WORLD_RENDER);
        if (world != null) {
            out.add(new Target(world.owner, world.method, world.descriptor,
                    HookSpec.Point.ENTRY, Hooks.WORLD_RENDER));
        }
        return out;
    }

    /** BlockPos is the adjacent cell already selected by the model renderer. */
    static List<Target> xraySides1889(Namespace namespace) {
        Target side = entryTarget(namespace, "net/minecraft/block/Block", "shouldSideBeRendered",
                "(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/BlockPos;Lnet/minecraft/util/EnumFacing;)Z",
                "(Ladq;Lcj;Lcq;)Z", HookSpec.EXPOSE_SIDE);
        return side == null ? java.util.Collections.emptyList() : java.util.Collections.singletonList(side);
    }

    /** Single-argument send and inbound play chat. Both pass the packet in slot 1. */
    public static List<Target> network1889(Namespace namespace) {
        List<Target> out = new ArrayList<>();
        if (namespace == Namespace.CB) return out;
        Target send = entryTarget(namespace, "net/minecraft/network/NetworkManager", "sendPacket",
                "(Lnet/minecraft/network/Packet;)V", "(Lff;)V", Hooks.PACKET_SEND);
        Target receive = entryTarget(namespace, "net/minecraft/client/network/NetHandlerPlayClient", "handleChat",
                "(Lnet/minecraft/network/play/server/S02PacketChat;)V", "(Lfy;)V", Hooks.PACKET_RECEIVE);
        if (send != null) {
            // Count every request, including those the subsequent decision defers.
            out.add(send);
            out.add(send.withHook(Hooks.PACKET_CANCEL, send.argumentSlot));
        }
        if (receive != null) {
            out.add(receive);
            out.add(receive.withHook(Hooks.CHAT_RECEIVE, receive.argumentSlot));
        }
        return out;
    }

    /** Resolves a no-argument Minecraft method (such as setIngameFocus) in the given namespace. */
    private static Target noArgTarget(Namespace namespace, String mcpOwner, String mcpMethod,
                                      String hook, MappingTable table) {
        String owner = mcpOwner;
        String method = mcpMethod;
        if (namespace == Namespace.SRG) {
            method = table.methodName(mcpOwner, mcpMethod, "()V");
        } else if (namespace == Namespace.NAMED) {
            // Official/Lunar names are used directly.
        } else {
            owner = table.className(mcpOwner);
            method = table.methodName(mcpOwner, mcpMethod, "()V");
        }
        if (owner == null || method == null) return null;
        return new Target(owner, method, "()V", HookSpec.Point.ENTRY, hook);
    }

    /** Look up the MCP signature before substituting the obfuscated argument types. */
    private static Target entryTarget(Namespace namespace, String mcpOwner, String mcpMethod,
                                      String mcpDesc, String obfDesc, String hook) {
        String owner = mcpOwner;
        String method = mcpMethod;
        String descriptor = mcpDesc;
        if (namespace == Namespace.SRG) {
            method = Mappings.forSrg("1.8.9").methodName(mcpOwner, mcpMethod, mcpDesc);
        } else if (namespace != Namespace.NAMED) {
            MappingTable table = Mappings.forObf("1.8.9");
            owner = table.className(mcpOwner);
            method = table.methodName(mcpOwner, mcpMethod, mcpDesc);
            descriptor = obfDesc;
        }
        if (owner == null || method == null) return null;
        return new Target(owner, method, descriptor, HookSpec.Point.ENTRY, hook, 1);
    }

    /**
     * 1.8.9 hooks for CheatBreaker. CB runs a fully obfuscated Minecraft fork; class and method
     * names were identified from the shipped patch jar (see {@code docs/CB_FINDINGS.md}) and can
     * change between CB builds, so they are kept as constants here rather than hardcoded in the
     * agent.
     */
    public static List<Target> cheatbreaker1889() {
        List<Target> out = new ArrayList<>();
        // 2026.11.0. Draw the overlay at updateDisplay() entry (after the world and GUIs were
        // rendered, just before Display.update) so runGameLoop's glClear cannot wipe it.
        out.add(new Target(CB_MC_CLASS, CB_MC_RUN_TICK, "()V", HookSpec.Point.ENTRY, Hooks.CLIENT_TICK));
        out.add(new Target(CB_MC_CLASS, CB_MC_UPDATE_DISPLAY, "()V", HookSpec.Point.ENTRY, Hooks.CLIENT_RENDER));
        // 2026.12.3 (all names re-randomized)
        out.add(new Target(CB_MC_CLASS_2026_12_3, CB_MC_RUN_TICK_2026_12_3, "()V",
                HookSpec.Point.ENTRY, Hooks.CLIENT_TICK));
        out.add(new Target(CB_MC_CLASS_2026_12_3, CB_MC_UPDATE_DISPLAY_2026_12_3, "()V",
                HookSpec.Point.ENTRY, Hooks.CLIENT_RENDER));
        // Cancel click-to-focus while the AAC overlay owns input.
        out.add(new Target(CB_MC_CLASS, CB_MC_SET_INGAME_FOCUS, "()V",
                HookSpec.Point.ENTRY, Hooks.FOCUS_CANCEL));
        out.add(new Target(CB_MC_CLASS_2026_12_3, CB_MC_SET_INGAME_FOCUS_2026_12_3, "()V",
                HookSpec.Point.ENTRY, Hooks.FOCUS_CANCEL));
        // Reach: override the crosshair after EntityRenderer#getMouseOver(float) for both builds.
        out.add(new Target("IllllIIIIlIIIlIlIlIlllIIl", "IlIIllIIIIlIlIllIlIIlIlll", "(F)V",
                HookSpec.Point.BEFORE_RETURN, Hooks.MOUSE_OVER_RETURN));
        out.add(new Target("IlllIlllllIlIIlllIIllIIll", "IllllIllIIIlIlIIllllIIllI", "(F)V",
                HookSpec.Point.BEFORE_RETURN, Hooks.MOUSE_OVER_RETURN));
        // NoSlow movement slowdown: MovementInputFromOptions#updatePlayerMoveState() return.
        out.add(new Target("IlllIllIlIlIlIlIlIlIIIIII", "IlIIllllIIIIIlIIIIllIIIll", "()V",
                HookSpec.Point.BEFORE_RETURN, Hooks.MOVE_INPUT_RETURN));
        out.add(new Target("IlIIlIlIIIllIIIlIllIllllI", "IlIlllIlIllIIIIlIlllIIIII", "()V",
                HookSpec.Point.BEFORE_RETURN, Hooks.MOVE_INPUT_RETURN));
        // Network send/receive entries for both builds. The decision hooks share the entry method
        // with the notification hooks and are converted by AacAgent.add().
        addCbNetwork(out, CB_NETWORK_CLASS, CB_NETWORK_SEND, CB_NETWORK_SEND_DESC,
                CB_NETWORK_HANDLER_CLASS, CB_HANDLE_CHAT, CB_HANDLE_CHAT_DESC);
        addCbNetwork(out, CB_NETWORK_CLASS_2026_12_3, CB_NETWORK_SEND_2026_12_3,
                CB_NETWORK_SEND_DESC_2026_12_3, CB_NETWORK_HANDLER_CLASS_2026_12_3,
                CB_HANDLE_CHAT_2026_12_3, CB_HANDLE_CHAT_DESC_2026_12_3);
        // World render: block dispatcher, entity render manager and world pass for both builds.
        addCbWorld(out, CB_RENDER_BLOCK_CLASS, CB_RENDER_BLOCK_METHOD, CB_RENDER_BLOCK_DESC,
                CB_RENDER_ENTITY_CLASS, CB_RENDER_ENTITY_METHOD, CB_RENDER_ENTITY_DESC,
                CB_WORLD_PASS_CLASS, CB_WORLD_PASS_METHOD, CB_WORLD_PASS_DESC);
        addCbWorld(out, CB_RENDER_BLOCK_CLASS_2026_12_3, CB_RENDER_BLOCK_METHOD_2026_12_3,
                CB_RENDER_BLOCK_DESC_2026_12_3, CB_RENDER_ENTITY_CLASS_2026_12_3,
                CB_RENDER_ENTITY_METHOD_2026_12_3, CB_RENDER_ENTITY_DESC_2026_12_3,
                CB_WORLD_PASS_CLASS_2026_12_3, CB_WORLD_PASS_METHOD_2026_12_3,
                CB_WORLD_PASS_DESC_2026_12_3);
        return out;
    }

    private static void addCbNetwork(List<Target> out, String manager, String send, String sendDesc,
                                     String handler, String chat, String chatDesc) {
        Target sendTarget = new Target(manager, send, sendDesc, HookSpec.Point.ENTRY,
                Hooks.PACKET_SEND, 1);
        out.add(sendTarget);
        out.add(new Target(manager, send, sendDesc, HookSpec.Point.ENTRY, Hooks.PACKET_CANCEL, 1));
        Target receiveTarget = new Target(handler, chat, chatDesc, HookSpec.Point.ENTRY,
                Hooks.PACKET_RECEIVE, 1);
        out.add(receiveTarget);
        out.add(new Target(handler, chat, chatDesc, HookSpec.Point.ENTRY, Hooks.CHAT_RECEIVE, 1));
    }

    private static void addCbWorld(List<Target> out, String blockClass, String blockMethod,
                                   String blockDesc, String entityClass, String entityMethod,
                                   String entityDesc, String worldClass, String worldMethod,
                                   String worldDesc) {
        out.add(new Target(blockClass, blockMethod, blockDesc, HookSpec.Point.ENTRY,
                Hooks.RENDER_BLOCK, 1));
        out.add(new Target(blockClass, blockMethod, blockDesc, HookSpec.Point.ENTRY,
                Hooks.RENDER_BLOCK_POS, 2));
        out.add(new Target(blockClass, blockMethod, blockDesc, HookSpec.Point.ENTRY,
                Hooks.RENDER_BLOCK_CANCEL, 1));
        Target entity = new Target(entityClass, entityMethod, entityDesc, HookSpec.Point.ENTRY,
                Hooks.RENDER_ENTITY, 1);
        out.add(entity);
        out.add(new Target(entityClass, entityMethod, entityDesc, HookSpec.Point.BEFORE_RETURN,
                Hooks.RENDER_ENTITY_RETURN, 1));
        out.add(new Target(worldClass, worldMethod, worldDesc, HookSpec.Point.ENTRY,
                Hooks.WORLD_RENDER));
    }

    /**
     * Chat send entry for CheatBreaker 1.8.9: EntityPlayer's direct parent declares
     * {@code IllIIIIllIIlIIIllIIllIlll(String)V}, called by the chat GUI on Enter and
     * forwarding to the chat packet (see docs/CB_CHAT_HOOK.md).
     */
    public static List<Target> cheatbreakerChat1889() {
        List<Target> out = new ArrayList<>();
        // 2026.11.0
        out.add(new Target("IlllIIIIlllIIIllllIIlIllI", "IllIIIIllIIlIIIllIIllIlll",
                "(Ljava/lang/String;)V", HookSpec.Point.ENTRY, "chatSend"));
        // 2026.12.3
        out.add(new Target(CB_CHAT_CLASS_2026_12_3, CB_CHAT_SEND_2026_12_3,
                "(Ljava/lang/String;)V", HookSpec.Point.ENTRY, "chatSend"));
        return out;
    }

    /** Builds a single target for an MCP class/method in OBF, SRG or NAMED namespace. */
    private static List<Target> named1889(Namespace namespace, String mcpOwner, String mcpMethod, String desc, String hook) {
        List<Target> out = new ArrayList<>();
        String owner;
        String method;
        if (namespace == Namespace.NAMED) {
            owner = mcpOwner;
            method = mcpMethod;
        } else if (namespace == Namespace.SRG) {
            MappingTable t = Mappings.forSrg("1.8.9");
            owner = mcpOwner;
            method = t.methodName(mcpOwner, mcpMethod, desc);
        } else {
            MappingTable t = Mappings.forObf("1.8.9");
            owner = t.className(mcpOwner);
            method = t.methodName(mcpOwner, mcpMethod, desc);
        }
        if (owner != null && method != null) {
            out.add(new Target(owner, method, desc, HookSpec.Point.ENTRY, hook));
        }
        return out;
    }

    private static List<Target> fromMapping(String mcpClass, String mcpMethod, String namedDesc, HookSpec.Point point, String hook, MappingTable table) {
        List<Target> out = new ArrayList<>();
        String owner = table.className(mcpClass);
        String method = table.methodName(mcpClass, mcpMethod, namedDesc);
        if (owner != null && method != null) {
            out.add(new Target(owner, method, namedDesc, point, hook));
        }
        return out;
    }
}

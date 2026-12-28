package uz.azamat.realphone;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** All rules live here; the client only asks and displays. */
public class Server {
    private static class Call {
        String peer;
        boolean outgoing, active;
        int ticks;
        final NBTTagList lines;
        Call(String peer, boolean outgoing, NBTTagList lines) {
            this.peer = peer;
            this.outgoing = outgoing;
            this.lines = lines;
        }
    }

    private static class Live {
        final Set<String> viewers = new HashSet<>(), likes = new HashSet<>();
        final NBTTagList comments = new NBTTagList();
    }

    private static final Map<String, Call> CALLS = new HashMap<>();
    private static final Map<String, Live> LIVE = new HashMap<>();
    private static long lastMinute = -1;
    private static int ticks;

    static void reset() {
        CALLS.clear();
        LIVE.clear();
        lastMinute = -1;
    }

    private static MinecraftServer server() { return FMLCommonHandler.instance().getMinecraftServerInstance(); }
    private static Data data() { return Data.get(server()); }
    private static EntityPlayerMP online(String n) { return server().getPlayerList().getPlayerByUsername(n); }
    private static long day() { return server().getWorld(0).getTotalWorldTime() / 24000L; }

    static boolean flag(EntityPlayerMP p, String key) { return data().player(p.getName()).getBoolean(key); }

    static boolean busy(EntityPlayerMP p) {
        String n = p.getName();
        if (CALLS.containsKey(n) || LIVE.containsKey(n)) return true;
        for (Live l : LIVE.values()) if (l.viewers.contains(n)) return true;
        return false;
    }

    private static boolean hasNet(NBTTagCompound me) {
        return me.getBoolean("internet") && me.hasKey("op") && day() < me.getLong("until") && me.getLong("kb") != 0;
    }

    /** kb of -1 means unlimited */
    private static void use(NBTTagCompound me, long kb) {
        long left = me.getLong("kb");
        if (left > 0) me.setLong("kb", Math.max(0, left - kb));
    }

    private static String num(String player) { return data().player(player).getString("number"); }

    static void sync(EntityPlayerMP p) { sync(p, null); }

    private static void sync(EntityPlayerMP p, String toast) {
        Data d = data();
        String name = p.getName();
        NBTTagCompound out = new NBTTagCompound();
        out.setString("name", name);
        NBTTagCompound me = d.player(name).copy();
        me.setBoolean("net", hasNet(me));
        me.setLong("days", Math.max(0, me.getLong("until") - day()));
        out.setTag("me", me);
        out.setTag("ops", d.root.getTagList("ops", 10).copy());

        NBTTagList groups = new NBTTagList();
        NBTTagList all = Data.list(d.root, "groups");
        for (int i = 0; i < all.tagCount(); i++) {
            NBTTagCompound g = all.getCompoundTagAt(i);
            if (isMember(g, name)) groups.appendTag(g.copy());
        }
        out.setTag("groups", groups);

        Call c = CALLS.get(name);
        if (c != null) {
            NBTTagCompound t = new NBTTagCompound();
            t.setString("peer", c.peer);
            t.setString("number", num(c.peer));
            t.setBoolean("out", c.outgoing);
            t.setBoolean("active", c.active);
            t.setTag("lines", c.lines.copy());
            out.setTag("call", t);
        }

        NBTTagList lives = new NBTTagList();
        for (Map.Entry<String, Live> e : LIVE.entrySet()) {
            NBTTagCompound t = new NBTTagCompound();
            t.setString("name", e.getKey());
            t.setInteger("viewers", e.getValue().viewers.size());
            t.setInteger("likes", e.getValue().likes.size());
            if (e.getValue().viewers.contains(name)) {
                out.setString("watching", e.getKey());
                t.setTag("comments", e.getValue().comments.copy());
            }
            if (e.getKey().equals(name)) t.setTag("comments", e.getValue().comments.copy());
            lives.appendTag(t);
        }
        out.setTag("lives", lives);
        out.setBoolean("streaming", LIVE.containsKey(name));
        if (toast != null && hasPhone(p)) out.setString("toast", toast);
        RealPhone.NET.sendTo(new Net.Sync(out), p);
    }

    /** Sync a player by name if online, optionally with a notification. */
    private static void tell(String name, String toast) {
        EntityPlayerMP p = online(name);
        if (p != null) sync(p, toast);
    }

    private static boolean isMember(NBTTagCompound g, String name) {
        NBTTagList m = g.getTagList("members", 8);
        for (int i = 0; i < m.tagCount(); i++) if (m.getStringTagAt(i).equals(name)) return true;
        return false;
    }

    private static boolean hasPhone(EntityPlayerMP p) {
        for (ItemStack s : p.inventory.mainInventory) if (works(s)) return true;
        return works(p.getHeldItemOffhand());
    }

    private static boolean works(ItemStack s) {
        return s.getItem() instanceof RealPhone.PhoneItem && !RealPhone.isOff(s) && RealPhone.battery(s) > 0;
    }

    private static void powerOff(EntityPlayerMP p, String modelId) {
        List<ItemStack> all = new ArrayList<>();
        all.add(p.getHeldItemMainhand());
        all.add(p.getHeldItemOffhand());
        all.addAll(p.inventory.mainInventory);
        for (ItemStack s : all) {
            if (works(s) && ((RealPhone.PhoneItem) s.getItem()).model.id.equals(modelId)) {
                RealPhone.setOff(s, true);
                p.inventoryContainer.detectAndSendChanges();
                break;
            }
        }
        if (!hasPhone(p)) {
            hangup(p.getName());
            stopLive(p.getName());
            leave(p.getName());
        }
    }

    private static int parse(String s, int min, int max) {
        try {
            int v = Integer.parseInt(s.trim());
            return v < min || v > max ? Integer.MIN_VALUE : v;
        } catch (NumberFormatException e) {
            return Integer.MIN_VALUE;
        }
    }

    static void handle(EntityPlayerMP p, String cmd, String[] a) {
        if (cmd.equals("paynet")) {
            paynet(p, a.length > 0 ? a[0].trim() : "");
            return;
        }
        if (cmd.equals("equip")) {
            equip(p);
            return;
        }
        if (!hasPhone(p)) return;
        if (cmd.equals("power")) {
            powerOff(p, a.length > 0 ? a[0] : "");
            sync(p);
            return;
        }
        Data d = data();
        String name = p.getName();
        NBTTagCompound me = d.player(name);
        String a0 = a.length > 0 ? a[0].trim() : "", a1 = a.length > 1 ? a[1].trim() : "", a2 = a.length > 2 ? a[2].trim() : "";
        String toast = null;
        switch (cmd) {
            case "number":
                if (!a0.matches("[0-9]{5,12}")) toast = "Nomer 5-12 ta raqam bo'lsin";
                else if (d.byNumber(a0) != null && !name.equals(d.byNumber(a0))) toast = "Bu nomer band";
                else {
                    me.setString("number", a0);
                    toast = "Sizning nomeringiz: " + a0;
                }
                break;
            case "toggle":
                if (a0.equals("internet") || a0.equals("silent") || a0.equals("saver") || a0.equals("light")) {
                    me.setBoolean(a0, !me.getBoolean(a0));
                }
                break;
            case "contact_add":
                if (a0.isEmpty() || !a1.matches("[0-9]{5,12}")) toast = "Ism va nomerni yozing";
                else {
                    NBTTagCompound c = new NBTTagCompound();
                    c.setString("name", a0);
                    c.setString("number", a1);
                    Data.push(me, "contacts", c, 50);
                }
                break;
            case "contact_del": {
                int i = parse(a0, 0, Data.list(me, "contacts").tagCount() - 1);
                if (i >= 0) Data.list(me, "contacts").removeTag(i);
                break;
            }
            case "msg":
                toast = message(d, name, a0, a1, a2.equals("gram") ? "gram" : "sms");
                break;
            case "wall":
                me.setInteger("wall", (me.getInteger("wall") + 1) % 6);
                break;
            case "bank": {
                String to = d.byNumber(a0);
                int sum = parse(a1, 100, 10000000);
                if (to == null) toast = "Bunday nomer yo'q";
                else if (to.equals(name)) toast = "O'zingizga o'tkazib bo'lmaydi";
                else if (sum < 0 || me.getLong("money") < sum) toast = "Summa noto'g'ri yoki balans yetarli emas";
                else if (!hasNet(me)) toast = "Internet yo'q";
                else {
                    me.setLong("money", me.getLong("money") - sum);
                    NBTTagCompound o = d.player(to);
                    o.setLong("money", o.getLong("money") + sum);
                    tell(to, name + " sizga " + sum + " so'm yubordi");
                    toast = sum + " so'm yuborildi";
                }
                break;
            }
            case "note_add":
                if (!a0.isEmpty()) {
                    NBTTagList l = Data.list(me, "notes");
                    l.appendTag(new NBTTagString(a0));
                    while (l.tagCount() > 10) l.removeTag(0);
                }
                break;
            case "note_del": {
                int i = parse(a0, 0, Data.list(me, "notes").tagCount() - 1);
                if (i >= 0) Data.list(me, "notes").removeTag(i);
                break;
            }
            case "alarm": {
                int h = parse(a0, 0, 23), m = parse(a1, 0, 59);
                me.setInteger("alarm", h >= 0 && m >= 0 ? h * 60 + m : -1);
                toast = h >= 0 && m >= 0 ? "Budilnik qo'yildi" : "Budilnik o'chirildi";
                break;
            }
            case "install":
                me.setBoolean("game_" + a0, !me.getBoolean("game_" + a0));
                break;
            case "call":
                toast = call(d, name, a0);
                break;
            case "answer": {
                Call c = CALLS.get(name);
                if (c != null && !c.outgoing) {
                    c.active = true;
                    Call other = CALLS.get(c.peer);
                    if (other != null) other.active = true;
                    tell(c.peer, "Qo'ng'iroq qabul qilindi");
                }
                break;
            }
            case "hangup":
                hangup(name);
                break;
            case "call_say": {
                Call c = CALLS.get(name);
                if (c != null && c.active && !a0.isEmpty()) {
                    c.lines.appendTag(new NBTTagString(name + ": " + a0));
                    while (c.lines.tagCount() > 20) c.lines.removeTag(0);
                    tell(c.peer, null);
                }
                break;
            }
            case "op_new": {
                NBTTagList ops = Data.list(d.root, "ops");
                boolean owns = false;
                for (int i = 0; i < ops.tagCount(); i++) owns |= ops.getCompoundTagAt(i).getString("owner").equals(name);
                int color = parse(a1, 0, 0xFFFFFF);
                if (owns) toast = "Sizda kompaniya bor";
                else if (a0.length() < 2 || a0.length() > 14 || Data.find(ops, a0) != null) toast = "Nom 2-14 harf va band bo'lmasin";
                else if (ops.tagCount() >= 12) toast = "Kompaniyalar soni to'ldi";
                else {
                    NBTTagCompound op = new NBTTagCompound();
                    op.setString("name", a0);
                    op.setString("owner", name);
                    op.setInteger("color", Math.max(0, color));
                    op.setTag("tariffs", new NBTTagList());
                    ops.appendTag(op);
                    toast = a0 + " ochildi";
                }
                break;
            }
            case "op_tariff": {
                NBTTagCompound op = owned(d, name);
                int price = parse(a1, 100, 10000000), gb = parse(a2, -1, 1000);
                if (op == null) break;
                NBTTagList t = Data.list(op, "tariffs");
                if (a0.isEmpty() || a0.length() > 12 || price < 0 || gb < -1 || gb == 0) toast = "Nom, narx, GB ni to'g'ri yozing (-1 cheksiz)";
                else if (t.tagCount() >= 5) toast = "Ko'pi bilan 5 ta tarif";
                else t.appendTag(Data.tariff(a0, price, gb));
                break;
            }
            case "op_del": {
                NBTTagCompound op = owned(d, name);
                if (op != null) {
                    int i = parse(a0, 0, Data.list(op, "tariffs").tagCount() - 1);
                    if (i >= 0) Data.list(op, "tariffs").removeTag(i);
                }
                break;
            }
            case "buy": {
                NBTTagCompound op = Data.find(Data.list(d.root, "ops"), a0);
                if (op == null) break;
                NBTTagList t = Data.list(op, "tariffs");
                int i = parse(a1, 0, t.tagCount() - 1);
                if (i < 0) break;
                NBTTagCompound tf = t.getCompoundTagAt(i);
                int price = tf.getInteger("price");
                if (me.getString("number").isEmpty()) toast = "Avval nomer oling";
                else if (me.getLong("money") < price) toast = "Balans yetarli emas. Paynetga boring";
                else {
                    me.setLong("money", me.getLong("money") - price);
                    me.setString("op", op.getString("name"));
                    me.setString("tariff", tf.getString("name"));
                    me.setLong("kb", tf.getInteger("gb") < 0 ? -1L : tf.getInteger("gb") * 1048576L);
                    me.setLong("until", day() + 30);
                    String owner = op.getString("owner");
                    if (!owner.isEmpty() && !owner.equals(name)) {
                        NBTTagCompound o = d.player(owner);
                        o.setLong("money", o.getLong("money") + price);
                        tell(owner, name + " tarifingizni oldi: +" + price);
                    }
                    toast = "Tarif ulandi: " + tf.getString("name");
                }
                break;
            }
            case "group_new": {
                NBTTagList g = Data.list(d.root, "groups");
                if (!hasNet(me)) toast = "Internet yo'q";
                else if (a0.length() < 2 || a0.length() > 14 || Data.find(g, a0) != null) toast = "Guruh nomi band yoki qisqa";
                else if (g.tagCount() >= 30) toast = "Guruhlar soni to'ldi";
                else {
                    NBTTagCompound n = new NBTTagCompound();
                    n.setString("name", a0);
                    NBTTagList m = new NBTTagList();
                    m.appendTag(new NBTTagString(name));
                    n.setTag("members", m);
                    g.appendTag(n);
                }
                break;
            }
            case "group_add": {
                NBTTagCompound g = Data.find(Data.list(d.root, "groups"), a0);
                String who = d.byNumber(a1);
                if (g == null || !isMember(g, name)) break;
                if (who == null) toast = "Bunday nomer yo'q";
                else if (!isMember(g, who)) {
                    g.getTagList("members", 8).appendTag(new NBTTagString(who));
                    tell(who, "MineGram: " + a0 + " guruhiga qo'shildingiz");
                }
                break;
            }
            case "group_msg": {
                NBTTagCompound g = Data.find(Data.list(d.root, "groups"), a0);
                if (g == null || !isMember(g, name) || a1.isEmpty()) break;
                if (!hasNet(me)) {
                    toast = "Internet yo'q";
                    break;
                }
                use(me, 100);
                NBTTagCompound m = new NBTTagCompound();
                m.setString("from", name);
                m.setString("text", a1);
                Data.push(g, "msgs", m, 40);
                NBTTagList members = g.getTagList("members", 8);
                for (int i = 0; i < members.tagCount(); i++) {
                    String who = members.getStringTagAt(i);
                    if (!who.equals(name) && hasNet(d.player(who))) tell(who, a0 + " - " + name + ": " + a1);
                }
                break;
            }
            case "live_start":
                if (!hasNet(me)) toast = "Efir uchun tarif va internet kerak";
                else {
                    LIVE.put(name, new Live());
                    for (EntityPlayerMP o : server().getPlayerList().getPlayers()) {
                        if (o != p) sync(o, "MineTube: " + name + " jonli efirda");
                    }
                }
                break;
            case "live_stop":
                stopLive(name);
                break;
            case "watch": {
                leave(name);
                Live l = LIVE.get(a0);
                if (l == null) toast = "Efir tugagan";
                else if (!hasNet(me)) toast = "Ko'rish uchun tarif va internet kerak";
                else {
                    l.viewers.add(name);
                    tell(a0, name + " efiringizni ko'ryapti");
                }
                break;
            }
            case "leave":
                leave(name);
                break;
            case "like":
                for (Map.Entry<String, Live> e : LIVE.entrySet()) {
                    if (e.getValue().viewers.contains(name) && e.getValue().likes.add(name)) {
                        tell(e.getKey(), name + " like bosdi");
                    }
                }
                break;
            case "comment":
                for (Map.Entry<String, Live> e : LIVE.entrySet()) {
                    Live l = e.getValue();
                    if (a0.isEmpty() || !(l.viewers.contains(name) || e.getKey().equals(name))) continue;
                    l.comments.appendTag(new NBTTagString(name + ": " + a0));
                    while (l.comments.tagCount() > 15) l.comments.removeTag(0);
                    tell(e.getKey(), null);
                    for (String v : l.viewers) if (!v.equals(name)) tell(v, null);
                }
                break;
            default:
                break;
        }
        d.markDirty();
        sync(p, toast);
    }

    private static NBTTagCompound owned(Data d, String name) {
        NBTTagList ops = Data.list(d.root, "ops");
        for (int i = 0; i < ops.tagCount(); i++) {
            if (ops.getCompoundTagAt(i).getString("owner").equals(name)) return ops.getCompoundTagAt(i);
        }
        return null;
    }

    private static String message(Data d, String from, String number, String text, String kind) {
        NBTTagCompound me = d.player(from);
        String to = d.byNumber(number);
        if (me.getString("number").isEmpty()) return "Avval nomer oling";
        if (to == null) return "Bunday nomer yo'q";
        if (text.isEmpty()) return null;
        if (kind.equals("gram")) {
            if (!hasNet(me)) return "MineGram uchun tarif va internet kerak";
            use(me, 100);
        }
        NBTTagCompound m = new NBTTagCompound();
        m.setString("from", me.getString("number"));
        m.setString("to", number);
        m.setString("text", text);
        m.setString("kind", kind);
        Data.push(me, "msgs", m, 80);
        if (!to.equals(from)) {
            Data.push(d.player(to), "msgs", m.copy(), 80);
            boolean show = !kind.equals("gram") || hasNet(d.player(to));
            if (show) tell(to, (kind.equals("gram") ? "MineGram " : "SMS ") + from + ": " + text);
        }
        return null;
    }

    private static String call(Data d, String from, String number) {
        String to = d.byNumber(number);
        if (d.player(from).getString("number").isEmpty()) return "Avval nomer oling";
        if (to == null) return "Bunday nomer yo'q";
        if (to.equals(from)) return "O'zingizga qo'ng'iroq qilib bo'lmaydi";
        EntityPlayerMP t = online(to);
        if (t == null || !hasPhone(t)) return "Abonent tarmoqda emas";
        if (CALLS.containsKey(to) || CALLS.containsKey(from)) return "Band";
        NBTTagList lines = new NBTTagList();
        CALLS.put(from, new Call(to, true, lines));
        CALLS.put(to, new Call(from, false, lines));
        sync(t, "Qo'ng'iroq: " + from);
        return null;
    }

    private static void hangup(String name) {
        Call c = CALLS.remove(name);
        if (c == null) return;
        CALLS.remove(c.peer);
        tell(c.peer, "Qo'ng'iroq tugadi");
    }

    private static void leave(String name) {
        for (Map.Entry<String, Live> e : LIVE.entrySet()) {
            if (e.getValue().viewers.remove(name)) tell(e.getKey(), null);
        }
    }

    private static void stopLive(String name) {
        Live l = LIVE.remove(name);
        if (l != null) for (String v : l.viewers) tell(v, name + " efirni tugatdi");
    }

    /** Voice goes to the other side of an active call, otherwise to the viewers of a stream. */
    static void voice(EntityPlayerMP from, Net.VoicePacket v) {
        if (v.count != 1 || v.data.length > 800) return;
        String name = from.getName();
        Call c = CALLS.get(name);
        if (c != null && c.active) {
            EntityPlayerMP p = online(c.peer);
            if (p != null) RealPhone.NET.sendTo(v, p);
            return;
        }
        Live l = LIVE.get(name);
        if (l == null) return;
        for (String n : l.viewers) {
            EntityPlayerMP p = online(n);
            if (p != null && p != from) RealPhone.NET.sendTo(v, p);
        }
    }

    /** Moves a phone from the backpack into the hand. */
    private static void equip(EntityPlayerMP p) {
        for (int i = 9; i < p.inventory.mainInventory.size(); i++) {
            ItemStack s = p.inventory.mainInventory.get(i);
            if (s.getItem() instanceof RealPhone.PhoneItem) {
                int hand = p.inventory.currentItem;
                p.inventory.mainInventory.set(i, p.inventory.mainInventory.get(hand));
                p.inventory.mainInventory.set(hand, s);
                p.inventoryContainer.detectAndSendChanges();
                return;
            }
        }
    }

    static void relay(EntityPlayerMP from, Net.Frame f) {
        Live l = LIVE.get(from.getName());
        if (l == null || f.count < 1 || f.count > Net.MAX_PARTS || f.index < 0 || f.index >= f.count) return;
        long kb = f.data.length / 1024 + 1;
        Data d = data();
        NBTTagCompound me = d.player(from.getName());
        if (!hasNet(me)) {
            stopLive(from.getName());
            sync(from, "Internet tugadi, efir to'xtadi");
            return;
        }
        List<String> drop = new ArrayList<>();
        for (String v : l.viewers) {
            EntityPlayerMP p = online(v);
            NBTTagCompound vd = d.player(v);
            if (p == null || !hasNet(vd)) {
                drop.add(v);
                continue;
            }
            use(vd, kb);
            RealPhone.NET.sendTo(f, p);
        }
        if (!l.viewers.isEmpty()) use(me, kb);
        d.markDirty();
        for (String v : drop) {
            l.viewers.remove(v);
            tell(v, "Internet yo'q, efir yopildi");
        }
    }

    private static void paynet(EntityPlayerMP p, String number) {
        Data d = data();
        String to = d.byNumber(number);
        String msg;
        if (to == null) msg = "Bunday nomer yo'q";
        else {
            int slot = -1;
            for (int i = 0; i < p.inventory.mainInventory.size(); i++) {
                if (p.inventory.mainInventory.get(i).getItem() == Items.GOLD_INGOT) {
                    slot = i;
                    break;
                }
            }
            if (slot < 0) msg = "Oltin quyma yo'q";
            else {
                p.inventory.mainInventory.get(slot).shrink(1);
                p.inventoryContainer.detectAndSendChanges();
                NBTTagCompound t = d.player(to);
                t.setLong("money", t.getLong("money") + 10000);
                d.markDirty();
                msg = number + " ga 10 000 so'm tushdi";
                if (!to.equals(p.getName())) tell(to, "Balans +10 000 so'm");
            }
        }
        sync(p, msg);
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || server() == null || ++ticks % 20 != 0) return;
        // a phone that died or left the inventory ends its call and stream
        for (EntityPlayerMP p : server().getPlayerList().getPlayers()) {
            if (busy(p) && !hasPhone(p)) {
                hangup(p.getName());
                stopLive(p.getName());
                leave(p.getName());
            }
        }
        // unanswered calls end after 30 s
        for (String n : new ArrayList<>(CALLS.keySet())) {
            Call c = CALLS.get(n);
            if (c != null && !c.active && ++c.ticks > 30) hangup(n);
        }
        // viewers refresh traffic once in a while
        if (ticks % 100 == 0) {
            for (EntityPlayerMP p : server().getPlayerList().getPlayers()) if (busy(p)) sync(p);
        }
        long t = (server().getWorld(0).getWorldTime() + 6000) % 24000;
        long minute = t * 60 / 1000;
        if (lastMinute >= 0 && minute != lastMinute) {
            for (EntityPlayerMP p : server().getPlayerList().getPlayers()) {
                int al = data().player(p.getName()).getInteger("alarm");
                boolean crossed = lastMinute < minute ? al > lastMinute && al <= minute : al > lastMinute || al <= minute;
                if (al >= 0 && crossed && minute - lastMinute < 100 && hasPhone(p)) sync(p, "Budilnik!");
            }
        }
        lastMinute = minute;
    }

    @SubscribeEvent
    public void login(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.player instanceof EntityPlayerMP) sync((EntityPlayerMP) e.player);
    }

    @SubscribeEvent
    public void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        String n = e.player.getName();
        hangup(n);
        stopLive(n);
        leave(n);
    }
}

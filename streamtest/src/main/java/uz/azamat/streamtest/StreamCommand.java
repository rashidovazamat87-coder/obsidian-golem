package uz.azamat.streamtest;

import java.util.List;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;

public class StreamCommand extends CommandBase {
    @Override
    public String getName() { return "stream"; }

    @Override
    public String getUsage(ICommandSender s) { return "/stream start | watch [nick] | leave | stop | big"; }

    @Override
    public int getRequiredPermissionLevel() { return 0; }

    @Override
    public boolean checkPermission(MinecraftServer server, ICommandSender s) { return true; }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        EntityPlayerMP p = getCommandSenderAsPlayer(sender);
        String a = args.length > 0 ? args[0].toLowerCase(java.util.Locale.ROOT) : "";
        switch (a) {
            case "start": ServerStreams.start(server, p); break;
            case "watch": ServerStreams.watch(server, p, args.length > 1 ? args[1] : null); break;
            case "leave": ServerStreams.leave(p); break;
            case "stop": ServerStreams.stop(server, p.getUniqueID()); break;
            case "big": StreamTest.NET.sendTo(new StateMessage(StateMessage.BIG, ""), p); break;
            default: ServerStreams.say(p, getUsage(sender));
        }
    }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender s, String[] args, BlockPos pos) {
        if (args.length == 1) return getListOfStringsMatchingLastWord(args, "start", "watch", "leave", "stop", "big");
        return getListOfStringsMatchingLastWord(args, server.getOnlinePlayerNames());
    }
}

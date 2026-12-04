/*
 * DiscordSRV - https://github.com/DiscordSRV/DiscordSRV
 *
 * Copyright (C) 2016 - 2024 Austin "Scarsz" Shapiro
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as
 * published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public
 * License along with this program.  If not, see
 * <http://www.gnu.org/licenses/gpl-3.0.html>.
 */

package github.scarsz.discordsrv.listeners;

import github.scarsz.discordsrv.Debug;
import github.scarsz.discordsrv.DiscordSRV;
import github.scarsz.discordsrv.util.LangUtil;
import github.scarsz.discordsrv.util.SchedulerUtil;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.events.guild.GuildBanEvent;
import net.dv8tion.jda.api.events.guild.GuildUnbanEvent;
import net.dv8tion.jda.api.exceptions.ErrorResponseException;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.requests.ErrorResponse;
import org.apache.commons.lang3.StringUtils;
import org.bukkit.BanList;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.Date;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

public class DiscordBanListener extends ListenerAdapter {

    @SuppressWarnings("deprecation") // something something paper component
    @Override
    public void onGuildBan(GuildBanEvent event) {
        if (!isSynchronizationGuild(event.getGuild())) {
            DiscordSRV.debug(Debug.BAN_SYNCHRONIZATION, "Not handling ban for user " + event.getUser() + " because " + event.getGuild() + " isn't one of the SynchronizationDiscordServers");
            return;
        }

        UUID linkedUuid = DiscordSRV.getPlugin().getAccountLinkManager().getUuid(event.getUser().getId());
        if (linkedUuid == null) {
            DiscordSRV.debug(Debug.BAN_SYNCHRONIZATION, "Not handling ban for user " + event.getUser() + " because they didn't have a linked account");
            return;
        }

        OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer(linkedUuid);
        if (!offlinePlayer.hasPlayedBefore()) return;

        if (!DiscordSRV.config().getBoolean("BanSynchronizationDiscordToMinecraft")) {
            DiscordSRV.debug(Debug.BAN_SYNCHRONIZATION, "Not handling ban for user " + event.getUser() + " because doing so is disabled in the config");
            return;
        }

        String reason = LangUtil.Message.BAN_DISCORD_TO_MINECRAFT.toString();
        BanList banList = Bukkit.getBanList(BanList.Type.NAME);
        if (banList.isBanned(offlinePlayer.getName())) return; // if they are already banned we don't want to overwrite the original ban reason
        banList.addBan(offlinePlayer.getName(), reason, (Date) null, "Discord");
        if (offlinePlayer.isOnline()) {
            // also kick them because adding them to the BanList isn't enough
            Player player = offlinePlayer.getPlayer();
            if (player != null) SchedulerUtil.runTaskForPlayer(DiscordSRV.getPlugin(), player, () -> player.kickPlayer(reason));
        }
    }

    @Override
    public void onGuildUnban(GuildUnbanEvent event) {
        if (!isSynchronizationGuild(event.getGuild())) {
            DiscordSRV.debug(Debug.BAN_SYNCHRONIZATION, "Not handling unban for user " + event.getUser() + " because " + event.getGuild() + " isn't one of the SynchronizationDiscordServers");
            return;
        }

        UUID linkedUuid = DiscordSRV.getPlugin().getAccountLinkManager().getUuid(event.getUser().getId());
        if (linkedUuid == null) {
            DiscordSRV.debug(Debug.BAN_SYNCHRONIZATION, "Not handling unban for user " + event.getUser() + " because they didn't have a linked account");
            return;
        }

        OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer(linkedUuid);
        if (!offlinePlayer.hasPlayedBefore()) return;

        if (!DiscordSRV.config().getBoolean("BanSynchronizationDiscordToMinecraft")) {
            DiscordSRV.debug(Debug.BAN_SYNCHRONIZATION, "Not handling unban for user " + event.getUser() + " because doing so is disabled in the config");
            return;
        }

        String playerName = offlinePlayer.getName();
        if (StringUtils.isBlank(playerName)) return; //this literally should not happen but intellij likes bitching about not null checking

        // with several synchronization Discord servers the player stays banned while any of the others still bans them
        List<Guild> otherGuilds = DiscordSRV.getPlugin().hasCustomSynchronizationGuilds()
                ? DiscordSRV.getPlugin().getSynchronizationGuilds().stream().filter(guild -> !guild.equals(event.getGuild())).collect(Collectors.toList())
                : java.util.Collections.<Guild>emptyList();
        if (otherGuilds.isEmpty()) {
            Bukkit.getBanList(BanList.Type.NAME).pardon(playerName);
            return;
        }

        String discordId = event.getUser().getId();
        AtomicInteger pending = new AtomicInteger(otherGuilds.size());
        AtomicBoolean stillBanned = new AtomicBoolean(false);
        Runnable checked = () -> {
            if (pending.decrementAndGet() > 0) return;
            if (stillBanned.get()) {
                DiscordSRV.debug(Debug.BAN_SYNCHRONIZATION, "Not pardoning " + playerName + " because " + discordId + " is still banned in another synchronization Discord server");
                return;
            }
            Bukkit.getBanList(BanList.Type.NAME).pardon(playerName);
        };
        for (Guild otherGuild : otherGuilds) {
            otherGuild.retrieveBanById(discordId).queue(
                    ban -> {
                        stillBanned.set(true);
                        checked.run();
                    },
                    failure -> {
                        boolean notBanned = failure instanceof ErrorResponseException
                                && ((ErrorResponseException) failure).getErrorResponse() == ErrorResponse.UNKNOWN_BAN;
                        if (!notBanned) {
                            // couldn't tell, so keep the ban rather than lifting it by mistake
                            stillBanned.set(true);
                            DiscordSRV.debug(Debug.BAN_SYNCHRONIZATION, "Failed to check if " + discordId + " is banned in " + otherGuild + ": " + failure.getMessage());
                        }
                        checked.run();
                    }
            );
        }
    }

    /**
     * Without SynchronizationDiscordServers every Discord server counts (the original behaviour).
     */
    private static boolean isSynchronizationGuild(Guild guild) {
        return !DiscordSRV.getPlugin().hasCustomSynchronizationGuilds()
                || DiscordSRV.getPlugin().getSynchronizationGuilds().contains(guild);
    }

}

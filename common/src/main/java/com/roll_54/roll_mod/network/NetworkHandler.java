package com.roll_54.roll_mod.network;

import com.roll_54.roll_mod.RollMod;
import com.roll_54.roll_mod.economy.network.CurrencyNetworking;
import com.roll_54.roll_mod.network.packet.DeathLogPackets;
import com.roll_54.roll_mod.network.packet.InvSeePackets;
import com.roll_54.roll_mod.network.packet.KitWindowPackets;
import com.roll_54.roll_mod.network.packet.RadioPackets;
import com.roll_54.roll_mod.network.packet.ClaimDailyBonusPacket;
import com.roll_54.roll_mod.network.packet.ClaimDailyTaskPacket;
import com.roll_54.roll_mod.network.packet.RerollDailyTaskPacket;
import com.roll_54.roll_mod.network.packet.DailyTaskToastPacket;
import com.roll_54.roll_mod.network.packet.OpenHubPacket;
import com.roll_54.roll_mod.network.packet.WelcomeResponsePacket;
import com.roll_54.roll_mod.network.packet.MeHatchConfigPacket;
import com.roll_54.roll_mod.network.packet.FriendActionPacket;
import com.roll_54.roll_mod.network.packet.ChatAccessPacket;
import com.roll_54.roll_mod.network.packet.ChatChannelPacket;
import com.roll_54.roll_mod.network.packet.MentionPingPacket;
import com.roll_54.roll_mod.network.packet.LevelRewardsPacket;
import com.roll_54.roll_mod.network.packet.ServerSettingPacket;
import com.roll_54.roll_mod.network.packet.EmojiPackets;
import com.roll_54.roll_mod.network.packet.HueriStatuePackets;
import com.roll_54.roll_mod.network.packet.HueriStatueSeenPacket;
import com.roll_54.roll_mod.network.packet.HistoryPackets;
import com.roll_54.roll_mod.network.packet.LeaderboardPackets;
import com.roll_54.roll_mod.network.packet.SkinPackets;
import com.roll_54.roll_mod.network.packet.SyncFriendDetailPacket;
import com.roll_54.roll_mod.network.packet.SyncFriendsPacket;
import com.roll_54.roll_mod.network.packet.drill.DrillThrottlePacket;
import com.roll_54.roll_mod.network.packet.drill.DrillVolumePacket;
import com.roll_54.roll_mod.network.packet.drill.DrillTrashFilterPacket;
import com.roll_54.roll_mod.network.packet.drill.OpenDrillConfigPacket;
import com.roll_54.roll_mod.network.packet.HomeActionPacket;
import com.roll_54.roll_mod.network.packet.KitActionPacket;
import com.roll_54.roll_mod.network.packet.SyncKitsPacket;
import com.roll_54.roll_mod.network.packet.OperatorTogglePacket;
import com.roll_54.roll_mod.network.packet.SyncOperatorsPacket;
import com.roll_54.roll_mod.network.packet.SyncPlayerStatusPacket;
import com.roll_54.roll_mod.network.packet.SyncModerationPacket;
import com.roll_54.roll_mod.network.packet.ModerationActionPacket;
import com.roll_54.roll_mod.network.packet.SyncLettersPacket;
import com.roll_54.roll_mod.network.packet.LetterComposePacket;
import com.roll_54.roll_mod.network.packet.LetterAcceptPacket;
import com.roll_54.roll_mod.network.packet.LetterDismissPacket;
import com.roll_54.roll_mod.network.packet.SyncTpaPacket;
import com.roll_54.roll_mod.network.packet.MoneyActionPacket;
import com.roll_54.roll_mod.network.packet.InteractionSettingPacket;
import com.roll_54.roll_mod.network.packet.KitNamePackets;
import com.roll_54.roll_mod.network.packet.SyncInteractionSettingsPacket;
import com.roll_54.roll_mod.network.packet.SyncMoneyPacket;
import com.roll_54.roll_mod.network.packet.TeleportActionPacket;
import com.roll_54.roll_mod.network.packet.TpaActionPacket;
import com.roll_54.roll_mod.network.packet.TpaModePacket;
import com.roll_54.roll_mod.network.packet.SyncHomesPacket;
import com.roll_54.roll_mod.network.packet.SyncWarpsPacket;
import com.roll_54.roll_mod.network.packet.TeleportCountdownPacket;
import com.roll_54.roll_mod.network.packet.WarpActionPacket;
import com.roll_54.roll_mod.network.packet.PacketLaunchRocket;
import com.roll_54.roll_mod.network.packet.armor.MultiProtectingGraviChestItemPacket;
import com.roll_54.roll_mod.network.packet.skin.SkinActionPacket;
import com.roll_54.roll_mod.network.packet.skin.SyncActiveSkinsPacket;
import com.roll_54.roll_mod.network.packet.skin.SyncUnlockedSkinsPacket;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

@EventBusSubscriber(modid = RollMod.MODID)
public class NetworkHandler {
    @SubscribeEvent
    public static void register(final RegisterPayloadHandlersEvent event) {
        final PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(
                PacketLaunchRocket.TYPE,
                PacketLaunchRocket.STREAM_CODEC,
                PacketLaunchRocket::handle
        );
        registrar.playToServer(
                MultiProtectingGraviChestItemPacket.TYPE,
                MultiProtectingGraviChestItemPacket.STREAM_CODEC,
                MultiProtectingGraviChestItemPacket::handle
        );
        registrar.playToServer(
                ClaimDailyTaskPacket.TYPE,
                ClaimDailyTaskPacket.STREAM_CODEC,
                ClaimDailyTaskPacket::handle
        );
        registrar.playToServer(
                RerollDailyTaskPacket.TYPE,
                RerollDailyTaskPacket.STREAM_CODEC,
                RerollDailyTaskPacket::handle
        );
        registrar.playToServer(
                ClaimDailyBonusPacket.TYPE,
                ClaimDailyBonusPacket.STREAM_CODEC,
                ClaimDailyBonusPacket::handle
        );
        registrar.playToServer(
                OpenHubPacket.TYPE,
                OpenHubPacket.STREAM_CODEC,
                OpenHubPacket::handle
        );
        registrar.playToServer(
                WelcomeResponsePacket.TYPE,
                WelcomeResponsePacket.STREAM_CODEC,
                WelcomeResponsePacket::handle
        );
        registrar.playToServer(
                HueriStatuePackets.Open.TYPE,
                HueriStatuePackets.Open.STREAM_CODEC,
                HueriStatuePackets.Open::handle
        );
        registrar.playToServer(
                HueriStatuePackets.Donate.TYPE,
                HueriStatuePackets.Donate.STREAM_CODEC,
                HueriStatuePackets.Donate::handle
        );
        registrar.playToClient(
                HueriStatuePackets.Players.TYPE,
                HueriStatuePackets.Players.STREAM_CODEC,
                HueriStatuePackets.Players::handle
        );
        registrar.playToClient(
                com.roll_54.roll_mod.network.packet.CropOddsSettingsPacket.TYPE,
                com.roll_54.roll_mod.network.packet.CropOddsSettingsPacket.STREAM_CODEC,
                com.roll_54.roll_mod.network.packet.CropOddsSettingsPacket::handle
        );
        registrar.playToClient(
                HueriStatueSeenPacket.TYPE,
                HueriStatueSeenPacket.STREAM_CODEC,
                HueriStatueSeenPacket::handle
        );
        registrar.playToClient(
                com.roll_54.roll_mod.prospecting.ProspectPacket.TYPE,
                com.roll_54.roll_mod.prospecting.ProspectPacket.STREAM_CODEC,
                com.roll_54.roll_mod.prospecting.ProspectPacket::handle
        );
        registrar.playToClient(
                ChatChannelPacket.TYPE,
                ChatChannelPacket.STREAM_CODEC,
                ChatChannelPacket::handle
        );
        registrar.playBidirectional(
                ServerSettingPacket.TYPE,
                ServerSettingPacket.STREAM_CODEC,
                ServerSettingPacket::handle
        );
        registrar.playToClient(
                LevelRewardsPacket.TYPE,
                LevelRewardsPacket.STREAM_CODEC,
                LevelRewardsPacket::handle
        );
        registrar.playToClient(
                com.roll_54.roll_mod.network.packet.OpenConfigPacket.TYPE,
                com.roll_54.roll_mod.network.packet.OpenConfigPacket.STREAM_CODEC,
                com.roll_54.roll_mod.network.packet.OpenConfigPacket::handle
        );
        registrar.playToClient(
                MentionPingPacket.TYPE,
                MentionPingPacket.STREAM_CODEC,
                MentionPingPacket::handle
        );
        registrar.playToClient(
                ChatAccessPacket.TYPE,
                ChatAccessPacket.STREAM_CODEC,
                ChatAccessPacket::handle
        );
        registrar.playToClient(
                EmojiPackets.EmojiList.TYPE,
                EmojiPackets.EmojiList.STREAM_CODEC,
                EmojiPackets.EmojiList::handle
        );
        registrar.playToServer(
                EmojiPackets.EmojiRequest.TYPE,
                EmojiPackets.EmojiRequest.STREAM_CODEC,
                EmojiPackets.EmojiRequest::handle
        );
        registrar.playToClient(
                EmojiPackets.EmojiImages.TYPE,
                EmojiPackets.EmojiImages.STREAM_CODEC,
                EmojiPackets.EmojiImages::handle
        );
        registrar.playToServer(
                LeaderboardPackets.Request.TYPE,
                LeaderboardPackets.Request.STREAM_CODEC,
                LeaderboardPackets.Request::handle
        );
        registrar.playToClient(
                LeaderboardPackets.Sync.TYPE,
                LeaderboardPackets.Sync.STREAM_CODEC,
                LeaderboardPackets.Sync::handle
        );
        registrar.playToServer(
                SkinPackets.Request.TYPE,
                SkinPackets.Request.STREAM_CODEC,
                SkinPackets.Request::handle
        );
        registrar.playToClient(
                SkinPackets.Sync.TYPE,
                SkinPackets.Sync.STREAM_CODEC,
                SkinPackets.Sync::handle
        );
        registrar.playToServer(
                HistoryPackets.Request.TYPE,
                HistoryPackets.Request.STREAM_CODEC,
                HistoryPackets.Request::handle
        );
        registrar.playToClient(
                HistoryPackets.Sync.TYPE,
                HistoryPackets.Sync.STREAM_CODEC,
                HistoryPackets.Sync::handle
        );
        registrar.playToServer(
                FriendActionPacket.TYPE,
                FriendActionPacket.STREAM_CODEC,
                FriendActionPacket::handle
        );
        registrar.playToClient(
                SyncFriendsPacket.TYPE,
                SyncFriendsPacket.STREAM_CODEC,
                SyncFriendsPacket::handle
        );
        registrar.playToClient(
                SyncFriendDetailPacket.TYPE,
                SyncFriendDetailPacket.STREAM_CODEC,
                SyncFriendDetailPacket::handle
        );
        registrar.playToServer(
                DrillThrottlePacket.TYPE,
                DrillThrottlePacket.STREAM_CODEC,
                DrillThrottlePacket::handle
        );
        registrar.playToClient(
                com.roll_54.roll_mod.network.packet.orescanner.OreScanResultPacket.TYPE,
                com.roll_54.roll_mod.network.packet.orescanner.OreScanResultPacket.STREAM_CODEC,
                com.roll_54.roll_mod.network.packet.orescanner.OreScanResultPacket::handle
        );
        registrar.playToServer(
                OpenDrillConfigPacket.TYPE,
                OpenDrillConfigPacket.STREAM_CODEC,
                OpenDrillConfigPacket::handle
        );
        registrar.playToServer(
                DrillVolumePacket.TYPE,
                DrillVolumePacket.STREAM_CODEC,
                DrillVolumePacket::handle
        );
        registrar.playToServer(
                DrillTrashFilterPacket.TYPE,
                DrillTrashFilterPacket.STREAM_CODEC,
                DrillTrashFilterPacket::handle
        );
        registrar.playToServer(
                WarpActionPacket.TYPE,
                WarpActionPacket.STREAM_CODEC,
                WarpActionPacket::handle
        );
        registrar.playToClient(
                SyncWarpsPacket.TYPE,
                SyncWarpsPacket.STREAM_CODEC,
                SyncWarpsPacket::handle
        );
        registrar.playToClient(
                TeleportCountdownPacket.TYPE,
                TeleportCountdownPacket.STREAM_CODEC,
                TeleportCountdownPacket::handle
        );
        registrar.playToServer(
                HomeActionPacket.TYPE,
                HomeActionPacket.STREAM_CODEC,
                HomeActionPacket::handle
        );
        registrar.playToClient(
                SyncHomesPacket.TYPE,
                SyncHomesPacket.STREAM_CODEC,
                SyncHomesPacket::handle
        );
        registrar.playToClient(
                com.roll_54.roll_mod.netherstorm.SyncStormPacket.TYPE,
                com.roll_54.roll_mod.netherstorm.SyncStormPacket.STREAM_CODEC,
                com.roll_54.roll_mod.netherstorm.SyncStormPacket::handle
        );
        registrar.playToClient(
                DailyTaskToastPacket.TYPE,
                DailyTaskToastPacket.STREAM_CODEC,
                DailyTaskToastPacket::handle
        );

        registrar.playToServer(
                SkinActionPacket.TYPE,
                SkinActionPacket.STREAM_CODEC,
                SkinActionPacket::handle
        );
        registrar.playToClient(
                SyncActiveSkinsPacket.TYPE,
                SyncActiveSkinsPacket.STREAM_CODEC,
                SyncActiveSkinsPacket::handle
        );
        registrar.playToClient(
                SyncUnlockedSkinsPacket.TYPE,
                SyncUnlockedSkinsPacket.STREAM_CODEC,
                SyncUnlockedSkinsPacket::handle
        );

        registrar.playToServer(
                KitActionPacket.TYPE,
                KitActionPacket.STREAM_CODEC,
                KitActionPacket::handle
        );
        registrar.playToClient(
                SyncKitsPacket.TYPE,
                SyncKitsPacket.STREAM_CODEC,
                SyncKitsPacket::handle
        );
        registrar.playToServer(
                TeleportActionPacket.TYPE,
                TeleportActionPacket.STREAM_CODEC,
                TeleportActionPacket::handle
        );
        registrar.playToServer(
                TpaActionPacket.TYPE,
                TpaActionPacket.STREAM_CODEC,
                TpaActionPacket::handle
        );
        registrar.playToServer(
                TpaModePacket.TYPE,
                TpaModePacket.STREAM_CODEC,
                TpaModePacket::handle
        );
        registrar.playToClient(
                SyncTpaPacket.TYPE,
                SyncTpaPacket.STREAM_CODEC,
                SyncTpaPacket::handle
        );
        registrar.playToClient(
                KitNamePackets.Sync.TYPE,
                KitNamePackets.Sync.STREAM_CODEC,
                KitNamePackets.Sync::handle
        );
        registrar.playToServer(
                KitNamePackets.Rename.TYPE,
                KitNamePackets.Rename.STREAM_CODEC,
                KitNamePackets.Rename::handle
        );
        registrar.playToServer(
                KitNamePackets.Describe.TYPE,
                KitNamePackets.Describe.STREAM_CODEC,
                KitNamePackets.Describe::handle
        );
        registrar.playToServer(
                KitNamePackets.Edit.TYPE,
                KitNamePackets.Edit.STREAM_CODEC,
                KitNamePackets.Edit::handle
        );
        registrar.playToServer(
                InteractionSettingPacket.TYPE,
                InteractionSettingPacket.STREAM_CODEC,
                InteractionSettingPacket::handle
        );
        registrar.playToClient(
                SyncInteractionSettingsPacket.TYPE,
                SyncInteractionSettingsPacket.STREAM_CODEC,
                SyncInteractionSettingsPacket::handle
        );
        registrar.playToServer(
                MoneyActionPacket.TYPE,
                MoneyActionPacket.STREAM_CODEC,
                MoneyActionPacket::handle
        );
        registrar.playToClient(
                SyncMoneyPacket.TYPE,
                SyncMoneyPacket.STREAM_CODEC,
                SyncMoneyPacket::handle
        );
        registrar.playToClient(
                com.roll_54.roll_mod.economy.minprice.SyncMinPricesPacket.TYPE,
                com.roll_54.roll_mod.economy.minprice.SyncMinPricesPacket.STREAM_CODEC,
                com.roll_54.roll_mod.economy.minprice.SyncMinPricesPacket::handle
        );
        registrar.playToServer(
                com.roll_54.roll_mod.economy.minprice.SaveMinPriceRecipesPacket.TYPE,
                com.roll_54.roll_mod.economy.minprice.SaveMinPriceRecipesPacket.STREAM_CODEC,
                com.roll_54.roll_mod.economy.minprice.SaveMinPriceRecipesPacket::handle
        );
        registrar.playToServer(
                OperatorTogglePacket.TYPE,
                OperatorTogglePacket.STREAM_CODEC,
                OperatorTogglePacket::handle
        );
        registrar.playToClient(
                SyncOperatorsPacket.TYPE,
                SyncOperatorsPacket.STREAM_CODEC,
                SyncOperatorsPacket::handle
        );
        registrar.playToClient(
                SyncPlayerStatusPacket.TYPE,
                SyncPlayerStatusPacket.STREAM_CODEC,
                SyncPlayerStatusPacket::handle
        );
        registrar.playToClient(
                SyncModerationPacket.TYPE,
                SyncModerationPacket.STREAM_CODEC,
                SyncModerationPacket::handle
        );
        registrar.playToServer(
                ModerationActionPacket.TYPE,
                ModerationActionPacket.STREAM_CODEC,
                ModerationActionPacket::handle
        );
        registrar.playToServer(
                RadioPackets.Tune.TYPE,
                RadioPackets.Tune.STREAM_CODEC,
                RadioPackets.Tune::handle
        );
        registrar.playToClient(
                RadioPackets.Sync.TYPE,
                RadioPackets.Sync.STREAM_CODEC,
                RadioPackets.Sync::handle
        );
        registrar.playToClient(
                RadioPackets.Broadcasts.TYPE,
                RadioPackets.Broadcasts.STREAM_CODEC,
                RadioPackets.Broadcasts::handle
        );
        registrar.playToServer(
                InvSeePackets.Open.TYPE,
                InvSeePackets.Open.STREAM_CODEC,
                InvSeePackets.Open::handle
        );
        registrar.playToServer(
                InvSeePackets.Back.TYPE,
                InvSeePackets.Back.STREAM_CODEC,
                InvSeePackets.Back::handle
        );
        registrar.playToClient(
                InvSeePackets.Layout.TYPE,
                InvSeePackets.Layout.STREAM_CODEC,
                InvSeePackets.Layout::handle
        );
        registrar.playToClient(
                KitWindowPackets.Layout.TYPE,
                KitWindowPackets.Layout.STREAM_CODEC,
                KitWindowPackets.Layout::handle
        );
        registrar.playToServer(
                KitWindowPackets.Preview.TYPE,
                KitWindowPackets.Preview.STREAM_CODEC,
                KitWindowPackets.Preview::handle
        );
        registrar.playToClient(
                KitWindowPackets.Contents.TYPE,
                KitWindowPackets.Contents.STREAM_CODEC,
                KitWindowPackets.Contents::handle
        );
        registrar.playToServer(
                com.roll_54.roll_mod.network.packet.BattlePassPackets.Act.TYPE,
                com.roll_54.roll_mod.network.packet.BattlePassPackets.Act.STREAM_CODEC,
                com.roll_54.roll_mod.network.packet.BattlePassPackets.Act::handle
        );
        registrar.playToClient(
                com.roll_54.roll_mod.network.packet.BattlePassPackets.Data.TYPE,
                com.roll_54.roll_mod.network.packet.BattlePassPackets.Data.STREAM_CODEC,
                com.roll_54.roll_mod.network.packet.BattlePassPackets.Data::handle
        );
        registrar.playToServer(
                com.roll_54.roll_mod.network.packet.StaffPackets.Act.TYPE,
                com.roll_54.roll_mod.network.packet.StaffPackets.Act.STREAM_CODEC,
                com.roll_54.roll_mod.network.packet.StaffPackets.Act::handle
        );
        registrar.playToClient(
                com.roll_54.roll_mod.network.packet.StaffPackets.Data.TYPE,
                com.roll_54.roll_mod.network.packet.StaffPackets.Data.STREAM_CODEC,
                com.roll_54.roll_mod.network.packet.StaffPackets.Data::handle
        );
        registrar.playToClient(
                com.roll_54.roll_mod.network.packet.FreezeIncidentPacket.TYPE,
                com.roll_54.roll_mod.network.packet.FreezeIncidentPacket.STREAM_CODEC,
                com.roll_54.roll_mod.network.packet.FreezeIncidentPacket::handle
        );
        registrar.playToServer(
                DeathLogPackets.Request.TYPE,
                DeathLogPackets.Request.STREAM_CODEC,
                DeathLogPackets.Request::handle
        );
        registrar.playToServer(
                DeathLogPackets.Act.TYPE,
                DeathLogPackets.Act.STREAM_CODEC,
                DeathLogPackets.Act::handle
        );
        registrar.playToClient(
                DeathLogPackets.Index.TYPE,
                DeathLogPackets.Index.STREAM_CODEC,
                DeathLogPackets.Index::handle
        );
        registrar.playToClient(
                DeathLogPackets.Deaths.TYPE,
                DeathLogPackets.Deaths.STREAM_CODEC,
                DeathLogPackets.Deaths::handle
        );
        registrar.playToClient(
                DeathLogPackets.Detail.TYPE,
                DeathLogPackets.Detail.STREAM_CODEC,
                DeathLogPackets.Detail::handle
        );
        registrar.playToClient(
                SyncLettersPacket.TYPE,
                SyncLettersPacket.STREAM_CODEC,
                SyncLettersPacket::handle
        );
        registrar.playToServer(
                LetterComposePacket.TYPE,
                LetterComposePacket.STREAM_CODEC,
                LetterComposePacket::handle
        );
        registrar.playToServer(
                LetterAcceptPacket.TYPE,
                LetterAcceptPacket.STREAM_CODEC,
                LetterAcceptPacket::handle
        );
        registrar.playToServer(
                LetterDismissPacket.TYPE,
                LetterDismissPacket.STREAM_CODEC,
                LetterDismissPacket::handle
        );
        registrar.playToServer(
                MeHatchConfigPacket.TYPE,
                MeHatchConfigPacket.STREAM_CODEC,
                MeHatchConfigPacket::handle
        );

        // The economy's payloads keep their own lists, but share this registrar: NeoForge allows a
        // mod one registrar per channel version, so each feature asking for its own registrar("1")
        // would be a duplicate registration under the same mod id.
        CurrencyNetworking.register(registrar);
        com.roll_54.roll_mod.economy.vendingblock.network.NetworkHandler.register(registrar);
    }
}

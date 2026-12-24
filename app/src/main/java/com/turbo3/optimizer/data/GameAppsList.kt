package com.turbo3.optimizer.data

enum class GameProfileMode(
    val titleVi: String,
    val subtitleVi: String,
    val cmdMode: String,
    val defaultDownscale: String?
) {
    COOL_SMOOTH(
        titleVi = "Mượt & Mát (Khuyên dùng)",
        subtitleVi = "Dọn RAM, ưu tiên khung hình ổn định + giảm tải GPU giữ máy mát 3–5°C",
        cmdMode = "2", // performance mode kết hợp downscale nhẹ 0.85 giữ mát
        defaultDownscale = "0.85"
    ),
    MAX_FPS(
        titleVi = "Bung Max FPS (Esports 120Hz)",
        subtitleVi = "Mở khóa Joyose + Khóa 120Hz + Render 100% + Giảm độ trễ cảm ứng",
        cmdMode = "2", // GAME_MODE_PERFORMANCE
        defaultDownscale = "disable"
    ),
    SUPER_COOL_BATTERY(
        titleVi = "Siêu Mát & Tiết Kiệm Pin",
        subtitleVi = "Chế độ Battery Game + Hạ render 0.75 giúp cày game lâu không nóng máy",
        cmdMode = "3", // GAME_MODE_BATTERY
        defaultDownscale = "0.75"
    )
}

data class PresetGame(
    val packageName: String,
    val label: String,
    val genre: String
)

object GameAppsList {
    val presets: List<PresetGame> = listOf(
        PresetGame("com.garena.game.kgvn", "Liên Quân Mobile", "MOBA 120FPS"),
        PresetGame("com.vng.pubgmobile", "PUBG Mobile VN", "Battle Royale"),
        PresetGame("com.tencent.ig", "PUBG Mobile Global", "Battle Royale"),
        PresetGame("com.dts.freefireth", "Free Fire", "Battle Royale"),
        PresetGame("com.dts.freefiremax", "Free Fire MAX", "Battle Royale"),
        PresetGame("com.miHoYo.GenshinImpact", "Genshin Impact", "Thế giới mở (Nặng GPU)"),
        PresetGame("com.HoYoverse.hkrpgoversea", "Honkai: Star Rail", "Nhập vai 3D"),
        PresetGame("com.HoYoverse.Nap", "Zenless Zone Zero", "Hành động 3D"),
        PresetGame("com.kurogame.wutheringwaves.global", "Wuthering Waves", "Thế giới mở (Nặng GPU)"),
        PresetGame("com.riotgames.league.wildrift", "LMHT: Tốc Chiến", "MOBA 120FPS"),
        PresetGame("com.vng.mlbbvn", "Mobile Legends: Bang Bang VN", "MOBA 120FPS"),
        PresetGame("com.mobile.legends", "Mobile Legends Global", "MOBA 120FPS"),
        PresetGame("com.garena.game.codm", "Call of Duty: Mobile Garena", "FPS"),
        PresetGame("com.vng.codmvn", "Call of Duty: Mobile VN", "FPS"),
        PresetGame("com.ea.gp.fifamobile", "EA SPORTS FC Mobile", "Thể thao"),
        PresetGame("com.garena.game.fcm", "FC Mobile VN", "Thể thao"),
        PresetGame("com.roblox.client", "Roblox", "Sandbox"),
        PresetGame("com.mojang.minecraftpe", "Minecraft", "Sandbox"),
        PresetGame("com.levelinfinite.sgameGlobal", "Honor of Kings (Vương Giả)", "MOBA 120FPS"),
        PresetGame("com.tencent.tmgp.sgame", "Vương Giả Vinh Diệu (CN)", "MOBA 120FPS")
    )
}

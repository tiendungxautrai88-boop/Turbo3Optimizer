package com.turbo3.optimizer.data

enum class GameProfileMode(
    val titleVi: String,
    val subtitleVi: String,
    val cmdMode: String,
    val targetFps: String,
    val defaultDownscale: String
) {
    GOLDEN_90_COOL(
        titleVi = "Mượt Mát 90FPS (Công thức Vàng)",
        subtitleVi = "Khóa 90FPS + Render 85% + Ổn định 4G/5G: Mượt rõ rệt mà mát hơn 120FPS tới 5–6°C",
        cmdMode = "2",
        targetFps = "90",
        defaultDownscale = "0.85"
    ),
    COOL_SMOOTH(
        titleVi = "120FPS Mát Cân Bằng",
        subtitleVi = "120FPS + Hạ tải điểm ảnh GPU 85% + Đóng băng app nền giữ máy mát 3–4°C",
        cmdMode = "2",
        targetFps = "120",
        defaultDownscale = "0.85"
    ),
    MAX_FPS(
        titleVi = "Bung Max 120FPS (Esports)",
        subtitleVi = "Tắt Joyose + Khóa cứng 120Hz + Render 100% sắc nét tối đa cho leo rank",
        cmdMode = "2",
        targetFps = "120",
        defaultDownscale = "disable"
    ),
    SUPER_COOL_BATTERY(
        titleVi = "Siêu Mát 60FPS & Tiết Kiệm Pin",
        subtitleVi = "60FPS + Render 75% + Tiết kiệm 4G/5G: Cày game/treo máy hàng giờ vẫn mát lạnh",
        cmdMode = "3",
        targetFps = "60",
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

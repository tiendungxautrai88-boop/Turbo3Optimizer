package com.turbo3.optimizer.data

data class NotificationApp(
    val packageName: String,
    val label: String,
    val category: String,
    val defaultSelected: Boolean = true
)

object NotificationAppsList {
    val items: List<NotificationApp> = listOf(
        // Nhắn tin & Mạng xã hội chính
        NotificationApp("com.facebook.orca", "Messenger", "Nhắn tin", defaultSelected = true),
        NotificationApp("com.facebook.katana", "Facebook", "Mạng xã hội", defaultSelected = true),
        NotificationApp("com.facebook.mlite", "Messenger Lite", "Nhắn tin", defaultSelected = true),
        NotificationApp("com.facebook.lite", "Facebook Lite", "Mạng xã hội", defaultSelected = false),
        NotificationApp("com.zing.zalo", "Zalo", "Nhắn tin", defaultSelected = true),
        NotificationApp("org.telegram.messenger", "Telegram", "Nhắn tin", defaultSelected = true),
        NotificationApp("org.telegram.messenger.web", "Telegram Direct", "Nhắn tin", defaultSelected = true),
        NotificationApp("org.thunderdog.challegram", "Telegram X", "Nhắn tin", defaultSelected = true),
        NotificationApp("com.instagram.android", "Instagram", "Mạng xã hội", defaultSelected = true),
        NotificationApp("com.instagram.barcelona", "Threads", "Mạng xã hội", defaultSelected = true),
        NotificationApp("com.discord", "Discord", "Nhắn tin", defaultSelected = true),
        NotificationApp("com.whatsapp", "WhatsApp", "Nhắn tin", defaultSelected = true),
        NotificationApp("com.viber.voip", "Viber", "Nhắn tin", defaultSelected = true),
        NotificationApp("jp.naver.line.android", "LINE", "Nhắn tin", defaultSelected = false),
        NotificationApp("com.tencent.mm", "WeChat", "Nhắn tin", defaultSelected = false),

        // Công việc & Email
        NotificationApp("com.google.android.gm", "Gmail", "Công việc & Email", defaultSelected = true),
        NotificationApp("com.microsoft.office.outlook", "Microsoft Outlook", "Công việc & Email", defaultSelected = true),
        NotificationApp("com.microsoft.teams", "Microsoft Teams", "Công việc & Email", defaultSelected = true),
        NotificationApp("com.Slack", "Slack", "Công việc & Email", defaultSelected = true),
        NotificationApp("com.larksuite.suite", "Lark", "Công việc & Email", defaultSelected = false),

        // Mua sắm, Xe công nghệ & Giải trí
        NotificationApp("com.shopee.vn", "Shopee", "Mua sắm & Đời sống", defaultSelected = true),
        NotificationApp("com.lazada.android", "Lazada", "Mua sắm & Đời sống", defaultSelected = false),
        NotificationApp("com.zhiliaoapp.musically", "TikTok (Global)", "Giải trí", defaultSelected = false),
        NotificationApp("com.ss.android.ugc.trill", "TikTok (Asia/VN)", "Giải trí", defaultSelected = true),
        NotificationApp("com.grabtaxi.passenger", "Grab", "Mua sắm & Đời sống", defaultSelected = true),
        NotificationApp("xyz.be.customer", "Be", "Mua sắm & Đời sống", defaultSelected = false),
        NotificationApp("com.GSM.Customer", "Xanh SM", "Mua sắm & Đời sống", defaultSelected = false),

        // Ví điện tử & Ngân hàng phổ biến (nhận biến động số dư)
        NotificationApp("com.mservice.momotransfer", "MoMo", "Ngân hàng & Ví", defaultSelected = true),
        NotificationApp("vn.com.vng.zalopay", "ZaloPay", "Ngân hàng & Ví", defaultSelected = false),
        NotificationApp("com.VCB", "VCB Digibank", "Ngân hàng & Ví", defaultSelected = true),
        NotificationApp("com.mbmobile", "MB Bank", "Ngân hàng & Ví", defaultSelected = true),
        NotificationApp("vn.com.techcombank.bb.app", "Techcombank Mobile", "Ngân hàng & Ví", defaultSelected = true),
        NotificationApp("com.vnpay.bidv", "BIDV SmartBanking", "Ngân hàng & Ví", defaultSelected = false),
        NotificationApp("com.vietinbank.ipay", "VietinBank iPay", "Ngân hàng & Ví", defaultSelected = false),
        NotificationApp("com.tpb.mb.gprsandroid", "TPBank Mobile", "Ngân hàng & Ví", defaultSelected = false),
        NotificationApp("mobile.acb.com.vn", "ACB ONE", "Ngân hàng & Ví", defaultSelected = false)
    )
}

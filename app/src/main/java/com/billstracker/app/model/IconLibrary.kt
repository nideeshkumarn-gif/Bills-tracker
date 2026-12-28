package com.billstracker.app.model

/** Emoji offered as category icons, by topic. */
object IconLibrary {
    const val DEFAULT = "🏷️"
    const val INTERNET = "Internet & phone"

    val groups: List<Pair<String, List<String>>> = listOf(
        "Food & drink" to "🍔 🍕 🍛 🍜 🍚 🥘 🍲 🌮 🌯 🥪 🍟 🍗 🍳 🥗 🍱 🍣 🍞 🥐 🧀 🥚 🥛 🍎 🍌 🥭 🍇 🥕 🌽 🍅 🥦 🌶️ 🧅 🍰 🎂 🍩 🍪 🍫 🍦 🍿 ☕ 🍵 🥤 🧃 🍺 🍷 🍸 🍽️",
        INTERNET to "🌐 🛜 📶 📡 📱 📞 ☎️ 💻 🖥️ ⌨️ 🖨️ 🎧 📺 📧",
        "Transport & travel" to "🚗 🚕 🛺 🚌 🚇 🚆 🏍️ 🛵 🚲 🛴 🚚 ✈️ 🚁 🚢 ⛵ ⛽ 🔋 🅿️ 🚦 🛞 🧳 🗺️ 🧭 🏨 🏖️ 🏔️ 🏕️ 🎫 🛂 🌍",
        "Home & bills" to "🏠 🏡 🏢 🏘️ 🔑 🛋️ 🛏️ 🚿 🚽 🪑 🧹 🧺 🧼 🧽 🔧 🔨 🛠️ 🪴 💡 🔌 🔥 💧 🚰 🗑️ 🧾 📬 ❄️ 🛡️",
        "Shopping" to "🛒 🛍️ 👕 👖 👗 🥻 👔 🧥 👟 👠 👜 🎒 👓 🕶️ ⌚ 💍 💎 💄 🧴 🧢 📷 🔦 🎁 📦 🏬 🏪",
        "Health & care" to "💊 🩺 🏥 💉 🦷 🩹 🚑 🧠 👁️ 🧘 🏋️ 🏃 🚴 🏊 💇 💅 💆 🧖 🪒 🪥 ❤️ 🧬",
        "Family & pets" to "👶 🍼 🧸 👨‍👩‍👧 👵 👫 💑 🤰 🐶 🐱 🐦 🐠 🐰 🐄 🐾 🦴 🏫 🚸",
        "Fun & sport" to "🎬 🎮 🎲 🎯 🎳 🎨 🎭 🎤 🎵 🎸 🎹 🎟️ 🎡 🎢 🎪 🎉 🎈 🪁 🏏 ⚽ 🏀 🏸 🎾 🏐 🏓 🥊 ♟️ 🏆 🎣 📖",
        "Work & study" to "💼 🧑‍💻 🧑‍🏫 🧑‍🔧 🧑‍🌾 👷 📚 🎓 ✏️ 📝 📎 📅 📊 📁 🔬 🧮 📰 🏭 🚜 🌾 ⚖️ 🏛️",
        "Money" to "💰 💵 💸 💳 🪙 🏦 🏧 📈 📉 🤝 🔁 📥 📤 ↩️ 🐷 💹 🧧 🔒 🎰 🥇",
        "Giving & festivals" to "🙏 🛕 🕌 ⛪ 🪔 🕯️ 💐 🌸 🌹 💌 💝 🎊 🎆 🎄 🌙 👰 🕊️ ♻️",
        "Symbols" to "🏷️ ⭐ 🌟 ✨ ⚡ 🌈 ☀️ 🌧️ 🌳 🍀 📌 🔔 ❗ ❓ ✅ 🚫 🔴 🟠 🟡 🟢 🔵 🟣 🟤 ⚫",
    ).map { (title, icons) -> title to icons.split(' ') }

    /** One-tap suggestions shown right in the category dialog. */
    fun suggestions(income: Boolean): List<String> =
        if (income) listOf(DEFAULT, "💼", "🧑‍💻", "🏢", "🏘️", "📈", "🎁", "🤝", "🪙", "💸")
        else listOf(DEFAULT, "🌐", "☕", "🍺", "🐶", "👶", "🧹", "🔧", "📱", "💻", "🎮", "⚽", "🎨", "🚗", "🏍️", "🧾", "🙏")
}

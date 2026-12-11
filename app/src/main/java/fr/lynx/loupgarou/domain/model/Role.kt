package fr.lynx.loupgarou.domain.model

enum class Camp { VILLAGE, WOLVES }

enum class Role(val camp: Camp) {
    VILLAGER(Camp.VILLAGE),
    WEREWOLF(Camp.WOLVES),
    SEER(Camp.VILLAGE),
    WITCH(Camp.VILLAGE),
    HUNTER(Camp.VILLAGE);

    companion object {
        fun fromCode(code: String?): Role? = entries.firstOrNull { it.name == code }
    }
}

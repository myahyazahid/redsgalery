package com.redproject.galeri

sealed interface Source {
    data object All : Source
    data class Album(val bucketId: Long) : Source
    data object Vault : Source
    /** Satu berkas saja, dibuka dari dashboard penyimpanan. */
    data class Single(val id: Long) : Source
}

/** Tumpukan layar sederhana, tanpa library navigasi. `secret` = bagian dari brankas. */
sealed interface Screen {
    val secret: Boolean get() = false

    data object Main : Screen
    data class AlbumDetail(val bucketId: Long, val name: String) : Screen
    data class Viewer(val source: Source, val start: Int) : Screen {
        override val secret: Boolean get() = source == Source.Vault
    }
    data object Trash : Screen
    data object Cleanup : Screen
    data object Storage : Screen
    data object Lock : Screen {
        override val secret: Boolean get() = true
    }
    data class Setup(val first: Boolean) : Screen {
        override val secret: Boolean get() = true
    }
    data object Vault : Screen {
        override val secret: Boolean get() = true
    }
    data object VaultPick : Screen {
        override val secret: Boolean get() = true
    }
}

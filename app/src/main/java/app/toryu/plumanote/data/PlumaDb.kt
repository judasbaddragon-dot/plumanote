package app.toryu.plumanote.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

/** O banco local (um arquivo SQLite dentro do app). Nada disso sai do aparelho. */
@Database(
    entities = [Item::class, Pasta::class, Etiqueta::class, ItemEtiqueta::class, Anotacao::class],
    version = 1,
    exportSchema = true,
)
abstract class PlumaDb : RoomDatabase() {
    abstract fun dao(): ItemDao

    companion object {
        /** Pastas que já nascem no primeiro uso (seção 5 da especificação). */
        val PASTAS_INICIAIS = listOf(PASTA_SOLTO to "Solto", "japones" to "Japonês", "pix" to "Pix", "ideias" to "Ideias")

        fun criar(ctx: Context): PlumaDb =
            Room.databaseBuilder(ctx, PlumaDb::class.java, "plumanote.db")
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        PASTAS_INICIAIS.forEachIndexed { i, (id, nome) ->
                            db.execSQL("INSERT INTO folders (id, name, color, createdAt) VALUES (?, ?, ?, ?)", arrayOf(id, nome, COR_PADRAO, i))
                        }
                    }
                })
                .build()
    }
}

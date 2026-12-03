package app.toryu.plumanote.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** O banco local (um arquivo SQLite dentro do app). Nada disso sai do aparelho. */
@Database(
    entities = [Item::class, Pasta::class, Etiqueta::class, ItemEtiqueta::class, Anotacao::class, Aba::class],
    version = 2,
    exportSchema = true,
)
abstract class PlumaDb : RoomDatabase() {
    abstract fun dao(): ItemDao

    companion object {
        /** Pastas que já nascem no primeiro uso (seção 5 da especificação). */
        val PASTAS_INICIAIS = listOf(PASTA_SOLTO to "Solto", "japones" to "Japonês", "pix" to "Pix", "ideias" to "Ideias")

        /** 1 → 2 (versão 1.1): abas do usuário e a coluna tabId nos itens. Nada é perdido. */
        val MIGRACAO_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE items ADD COLUMN tabId TEXT")
                db.execSQL("CREATE TABLE IF NOT EXISTS `abas` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `position` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_items_tabId` ON `items` (`tabId`)")
            }
        }

        fun criar(ctx: Context): PlumaDb =
            Room.databaseBuilder(ctx, PlumaDb::class.java, "plumanote.db")
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        PASTAS_INICIAIS.forEachIndexed { i, (id, nome) ->
                            db.execSQL("INSERT INTO folders (id, name, color, createdAt) VALUES (?, ?, ?, ?)", arrayOf(id, nome, COR_PADRAO, i))
                        }
                    }
                })
                .addMigrations(MIGRACAO_1_2)
                .build()
    }
}

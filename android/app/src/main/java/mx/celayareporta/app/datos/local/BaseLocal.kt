package mx.celayareporta.app.datos.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/** Copia local de cada reporte (para verlo sin internet y detectar cambios de estatus). */
@Entity(tableName = "reporte_local")
data class ReporteLocal(
    @PrimaryKey val id: String,
    /** El reporte completo tal como lo mandó el puente (JSON). */
    val json: String,
    val estatus: Int?,
    val eventos: Int,
    val actualizado: Long,
    /** Foto procesada guardada en el teléfono (para verla en el detalle). */
    val fotoLocal: String? = null,
)

/**
 * Reporte guardado SIN SEÑAL. Estados:
 *  esperando_senal → (vuelve el internet, la IA lo analiza) → listo_para_revisar → (el vecino lo envía) se borra.
 */
@Entity(tableName = "pendiente")
data class Pendiente(
    @PrimaryKey val id: String,
    val fotoRuta: String?,
    val texto: String?,
    val lat: Double,
    val lng: Double,
    val precisionM: Double?,
    val enElLugar: Boolean,
    val capturadaEn: String?,
    val creado: Long,
    val estado: String,
    val propuestaJson: String? = null,
    val error: String? = null,
)

@Dao
interface ReportesDao {
    @Query("SELECT * FROM reporte_local ORDER BY actualizado DESC")
    fun observar(): Flow<List<ReporteLocal>>

    @Query("SELECT * FROM reporte_local")
    suspend fun todos(): List<ReporteLocal>

    @Query("SELECT * FROM reporte_local WHERE id = :id")
    suspend fun uno(id: String): ReporteLocal?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun guardar(r: ReporteLocal)

    @Query("DELETE FROM reporte_local")
    suspend fun borrarTodo()
}

@Dao
interface PendientesDao {
    @Query("SELECT * FROM pendiente ORDER BY creado DESC")
    fun observar(): Flow<List<Pendiente>>

    @Query("SELECT * FROM pendiente WHERE estado = 'esperando_senal' ORDER BY creado")
    suspend fun porAnalizar(): List<Pendiente>

    @Query("SELECT * FROM pendiente WHERE id = :id")
    suspend fun uno(id: String): Pendiente?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun guardar(p: Pendiente)

    @Query("DELETE FROM pendiente WHERE id = :id")
    suspend fun borrar(id: String)

    @Query("DELETE FROM pendiente")
    suspend fun borrarTodo()
}

@Database(entities = [ReporteLocal::class, Pendiente::class], version = 1, exportSchema = true)
abstract class BaseLocal : RoomDatabase() {
    abstract fun reportes(): ReportesDao
    abstract fun pendientes(): PendientesDao

    companion object {
        fun crear(ctx: Context): BaseLocal =
            Room.databaseBuilder(ctx, BaseLocal::class.java, "celaya_reporta.db").fallbackToDestructiveMigration().build()

        /** Para pruebas: en memoria y con consultas en el mismo hilo (determinista). */
        fun enMemoria(ctx: Context): BaseLocal =
            Room.inMemoryDatabaseBuilder(ctx, BaseLocal::class.java)
                .allowMainThreadQueries()
                .setQueryExecutor { it.run() }
                .setTransactionExecutor { it.run() }
                .build()
    }
}

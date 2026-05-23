package com.balancabionpendancia.tcc2

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.lifecycle.lifecycleScope
import com.balancabionpendancia.tcc2.databinding.ActivityMainBinding
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var healthConnectClient: HealthConnectClient

    private val permissions = setOf(
        HealthPermission.getReadPermission(WeightRecord::class),
        HealthPermission.getReadPermission(BodyFatRecord::class)
    )

    private val requestPermissionLauncher =
        registerForActivityResult(
            PermissionController.createRequestPermissionResultContract()
        ) { grantedPermissions ->

            if (grantedPermissions.containsAll(permissions)) {
                lerDadosHealthConnect()
            } else {
                binding.tvStatus.text =
                    "Permissões negadas.\nAutorize o acesso ao peso e gordura corporal no Health Connect."
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        verificarDisponibilidadeHealthConnect()

        binding.btnLerDados.setOnClickListener {
            verificarPermissoes()
        }
    }

    private fun verificarDisponibilidadeHealthConnect() {
        val status = HealthConnectClient.getSdkStatus(this)

        when (status) {
            HealthConnectClient.SDK_AVAILABLE -> {
                healthConnectClient = HealthConnectClient.getOrCreate(this)
                binding.tvStatus.text = "Health Connect disponível. Clique para ler os dados."
            }

            HealthConnectClient.SDK_UNAVAILABLE -> {
                binding.tvStatus.text =
                    "Health Connect não está disponível neste aparelho."
                binding.btnLerDados.isEnabled = false
            }

            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> {
                binding.tvStatus.text =
                    "Health Connect precisa ser instalado ou atualizado."
                binding.btnLerDados.isEnabled = false
            }

            else -> {
                binding.tvStatus.text = "Status desconhecido do Health Connect."
                binding.btnLerDados.isEnabled = false
            }
        }
    }

    private fun verificarPermissoes() {
        lifecycleScope.launch {
            try {
                val permissoesConcedidas =
                    healthConnectClient.permissionController.getGrantedPermissions()

                if (permissoesConcedidas.containsAll(permissions)) {
                    lerDadosHealthConnect()
                } else {
                    requestPermissionLauncher.launch(permissions)
                }

            } catch (e: Exception) {
                binding.tvStatus.text =
                    "Erro ao verificar permissões:\n${e.localizedMessage}"
            }
        }
    }

    private fun lerDadosHealthConnect()  {
        lifecycleScope.launch {
            try {
                binding.tvStatus.text = "Lendo dados do Health Connect..."

                val dataFinal = Instant.now()
                val dataInicial = dataFinal.minus(365, ChronoUnit.DAYS)

                val filtroTempo = TimeRangeFilter.between(
                    dataInicial,
                    dataFinal
                )

                val respostaPeso = healthConnectClient.readRecords(
                    ReadRecordsRequest(
                        recordType = WeightRecord::class,
                        timeRangeFilter = filtroTempo
                    )
                )

                val respostaGordura = healthConnectClient.readRecords(
                    ReadRecordsRequest(
                        recordType = BodyFatRecord::class,
                        timeRangeFilter = filtroTempo
                    )
                )

                val ultimoPeso = respostaPeso.records.maxByOrNull { it.time }
                val ultimaGordura = respostaGordura.records.maxByOrNull { it.time }

                atualizarInterface(
                    peso = ultimoPeso,
                    gordura = ultimaGordura,
                    totalPesos = respostaPeso.records.size,
                    totalGorduras = respostaGordura.records.size
                )

            } catch (e: SecurityException) {
                binding.tvStatus.text =
                    "Erro de permissão.\nVerifique se o acesso foi autorizado no Health Connect."

            } catch (e: Exception) {
                binding.tvStatus.text =
                    "Erro ao ler dados:\n${e.localizedMessage}"
            }
        }
    }

    private fun atualizarInterface(
        peso: WeightRecord?,
        gordura: BodyFatRecord?,
        totalPesos: Int,
        totalGorduras: Int
    ) {
        val formatadorData = DateTimeFormatter
            .ofPattern("dd/MM/yyyy HH:mm")
            .withZone(ZoneId.systemDefault())

        binding.tvPeso.text = if (peso != null) {
            "Peso: %.2f kg".format(peso.weight.inKilograms)
        } else {
            "Peso: -- kg"
        }

        binding.tvGordura.text = if (gordura != null) {
            "Gordura: %.1f %%".format(gordura.percentage.value)
        } else {
            "Gordura: -- %"
        }

        binding.tvDataMedicao.text = when {
            peso != null -> {
                "Data do peso: ${formatadorData.format(peso.time)}"
            }

            gordura != null -> {
                "Data da gordura: ${formatadorData.format(gordura.time)}"
            }

            else -> {
                "Data: --"
            }
        }

        binding.tvStatus.text = when {
            peso != null || gordura != null -> {
                """
                Dados lidos com sucesso!

                Registros de peso encontrados: $totalPesos
                Registros de gordura encontrados: $totalGorduras
                """.trimIndent()
            }

            else -> {
                """
                Nenhum dado encontrado no Health Connect.

                Registros de peso encontrados: $totalPesos
                Registros de gordura encontrados: $totalGorduras

                Verifique se a balança ou o app da balança está sincronizando com o Health Connect.
                """.trimIndent()
            }
        }
    }
}
package com.balancabionpendancia.tcc2

import android.content.Intent
import android.net.Uri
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

            if (grantedPermissions.contains(
                    HealthPermission.getReadPermission(WeightRecord::class)
                )
            ) {
                lerDadosHealthConnect()
            } else {
                binding.tvStatus.text =
                    "Permissão de peso negada.\n\nAbra o Health Connect e permita o acesso ao peso para o app TCC2."
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        iniciarHealthConnect()

        binding.btnLerDados.setOnClickListener {
            verificarPermissoesELer()
        }

        /*
        Caso você tenha um botão no XML para abrir o Health Connect,
        crie um botão com id btnAbrirHealthConnect e descomente:

        binding.btnAbrirHealthConnect.setOnClickListener {
            abrirConfiguracoesHealthConnect()
        }
        */
    }

    private fun iniciarHealthConnect() {
        val status = HealthConnectClient.getSdkStatus(this)

        when (status) {
            HealthConnectClient.SDK_AVAILABLE -> {
                healthConnectClient = HealthConnectClient.getOrCreate(this)

                binding.tvStatus.text =
                    "Health Connect disponível.\nClique em Sincronizar Dados."

                binding.btnLerDados.isEnabled = true
            }

            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> {
                binding.tvStatus.text =
                    "Health Connect precisa ser instalado ou atualizado."

                binding.btnLerDados.isEnabled = false

                abrirPlayStoreHealthConnect()
            }

            HealthConnectClient.SDK_UNAVAILABLE -> {
                binding.tvStatus.text =
                    "Health Connect não está disponível neste aparelho."

                binding.btnLerDados.isEnabled = false
            }

            else -> {
                binding.tvStatus.text =
                    "Não foi possível verificar o Health Connect."

                binding.btnLerDados.isEnabled = false
            }
        }
    }

    private fun verificarPermissoesELer() {
        lifecycleScope.launch {
            try {
                val permissoesConcedidas =
                    healthConnectClient.permissionController.getGrantedPermissions()

                val permissaoPeso =
                    HealthPermission.getReadPermission(WeightRecord::class)

                if (permissoesConcedidas.contains(permissaoPeso)) {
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

    private fun lerDadosHealthConnect() {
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

                val ultimoPeso = respostaPeso.records.maxByOrNull {
                    it.time
                }

                var ultimaGordura: BodyFatRecord? = null
                var totalGorduras = 0
                var mensagemGordura = ""

                try {
                    val respostaGordura = healthConnectClient.readRecords(
                        ReadRecordsRequest(
                            recordType = BodyFatRecord::class,
                            timeRangeFilter = filtroTempo
                        )
                    )

                    ultimaGordura = respostaGordura.records.maxByOrNull {
                        it.time
                    }

                    totalGorduras = respostaGordura.records.size

                } catch (e: SecurityException) {
                    mensagemGordura =
                        "\n\nGordura corporal sem permissão ou não disponível no Health Connect."

                } catch (e: Exception) {
                    mensagemGordura =
                        "\n\nNão foi possível ler gordura corporal: ${e.localizedMessage}"
                }

                atualizarInterface(
                    peso = ultimoPeso,
                    gordura = ultimaGordura,
                    totalPesos = respostaPeso.records.size,
                    totalGorduras = totalGorduras,
                    mensagemExtraGordura = mensagemGordura
                )

            } catch (e: SecurityException) {
                binding.tvStatus.text =
                    "Erro de permissão.\n\nO app ainda não tem acesso ao peso no Health Connect."

            } catch (e: Exception) {
                binding.tvStatus.text =
                    "Erro ao ler dados do Health Connect:\n${e.localizedMessage}"
            }
        }
    }

    private fun atualizarInterface(
        peso: WeightRecord?,
        gordura: BodyFatRecord?,
        totalPesos: Int,
        totalGorduras: Int,
        mensagemExtraGordura: String
    ) {
        val formatadorData = DateTimeFormatter
            .ofPattern("dd/MM/yyyy HH:mm")
            .withZone(ZoneId.systemDefault())

        if (peso != null) {
            binding.tvPeso.text =
                "Peso: %.2f kg".format(peso.weight.inKilograms)

            binding.tvDataMedicao.text =
                "Data do peso: ${formatadorData.format(peso.time)}"
        } else {
            binding.tvPeso.text = "Peso: -- kg"
            binding.tvDataMedicao.text = "Data: --"
        }

        if (gordura != null) {
            binding.tvGordura.text =
                "Gordura corporal: %.1f %%".format(gordura.percentage.value)
        } else {
            binding.tvGordura.text =
                "Gordura corporal: não disponível"
        }

        binding.tvStatus.text = when {
            peso != null && gordura != null -> {
                """
                Dados lidos com sucesso!

                Registros de peso encontrados: $totalPesos
                Registros de gordura corporal encontrados: $totalGorduras
                """.trimIndent()
            }

            peso != null && gordura == null -> {
                """
                Peso lido com sucesso!

                Registros de peso encontrados: $totalPesos
                Registros de gordura corporal encontrados: $totalGorduras

                Observação:
                A gordura corporal não foi encontrada no Health Connect.
                Isso normalmente acontece quando o app da balança não envia esse dado para o Health Connect.
                $mensagemExtraGordura
                """.trimIndent()
            }

            peso == null && gordura != null -> {
                """
                Gordura corporal encontrada, mas nenhum peso foi encontrado.

                Registros de peso encontrados: $totalPesos
                Registros de gordura corporal encontrados: $totalGorduras
                """.trimIndent()
            }

            else -> {
                """
                Nenhum dado encontrado no Health Connect.

                Registros de peso encontrados: $totalPesos
                Registros de gordura corporal encontrados: $totalGorduras

                Verifique:
                1. Se existe peso cadastrado no Health Connect.
                2. Se o app TCC2 tem permissão de leitura.
                3. Se o app da balança está sincronizando com o Health Connect.
                $mensagemExtraGordura
                """.trimIndent()
            }
        }
    }

    private fun abrirConfiguracoesHealthConnect() {
        try {
            val intent = Intent("android.health.connect.action.HEALTH_CONNECT_SETTINGS")
            startActivity(intent)
        } catch (e: Exception) {
            binding.tvStatus.text =
                "Não foi possível abrir o Health Connect:\n${e.localizedMessage}"
        }
    }

    private fun abrirPlayStoreHealthConnect() {
        try {
            val uri = Uri.parse("market://details?id=com.google.android.apps.healthdata")
            val intent = Intent(Intent.ACTION_VIEW, uri)
            startActivity(intent)
        } catch (e: Exception) {
            val uri = Uri.parse(
                "https://play.google.com/store/apps/details?id=com.google.android.apps.healthdata"
            )
            val intent = Intent(Intent.ACTION_VIEW, uri)
            startActivity(intent)
        }
    }
}
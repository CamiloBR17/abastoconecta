package com.brsoftlutions.abastoconecta

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.brsoftlutions.abastoconecta.data.remote.ApiClient
import com.brsoftlutions.abastoconecta.data.remote.ProductoDto
import com.brsoftlutions.abastoconecta.ui.theme.AbastoConectaTheme
import kotlinx.coroutines.CancellationException

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        setContent {
            AbastoConectaTheme {
                DiagnosticoApi()
            }
        }
    }
}

@Composable
fun DiagnosticoApi() {

    var estado by remember {
        mutableStateOf("Conectando con el servidor...")
    }

    var productos by remember {
        mutableStateOf(emptyList<ProductoDto>())
    }

    var cargando by remember {
        mutableStateOf(true)
    }

    var intento by remember {
        mutableIntStateOf(0)
    }

    LaunchedEffect(intento) {

        cargando = true
        productos = emptyList()
        estado = "Conectando con el servidor..."

        try {
            val respuesta = ApiClient.api.estado()

            productos = ApiClient.api.productos()

            estado = "${respuesta.nombre}: ${respuesta.estado}"

        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            estado = "Error: ${e.javaClass.simpleName}"
        } finally {
            cargando = false
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize()
    ) { paddingValues ->

        Column(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            Text(
                text = "AbastoConecta",
                style = MaterialTheme.typography.headlineMedium
            )

            Text("Diagnóstico de conexión REST")

            HorizontalDivider()

            Text(estado)

            if (cargando) {
                CircularProgressIndicator()
            }

            Text("Productos recibidos: ${productos.size}")

            Button(
                onClick = { intento++ },
                enabled = !cargando
            ) {
                Text("Volver a consultar")
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                items(productos, key = { it.id }) { producto ->

                    Card(
                        modifier = Modifier.fillMaxWidth()
                    ) {

                        Column(
                            modifier = Modifier.padding(16.dp)
                        ) {

                            Text(
                                producto.nombre,
                                style = MaterialTheme.typography.titleMedium
                            )

                            Text(producto.presentacion)

                            Text("Precio: \$${producto.precio} MXN")

                            Text("Existencias: ${producto.stock}")
                        }
                    }
                }
            }
        }
    }
}

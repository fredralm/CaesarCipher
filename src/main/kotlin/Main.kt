import api.cipherRoutes
import caesarcipher.CipherService
import io.github.smiley4.ktorswaggerui.SwaggerUI
import io.github.smiley4.ktorswaggerui.routing.openApiSpec
import io.github.smiley4.ktorswaggerui.routing.swaggerUI
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.routing.*

fun main() {
    embeddedServer(Netty, port = 8080, host = "0.0.0.0", module = Application::module).start(wait = true)
}

fun Application.module() {
    install(ContentNegotiation) { json() }
    install(SwaggerUI) {
        info {
            title = "Caesar Cipher API"
            version = "1.0"
            description = "Encrypt and decrypt text files using the Caesar cipher"
        }
        server {
            url = "http://localhost:8080"
        }
    }
    routing {
        openApiSpec()
        route("/swagger") {
            swaggerUI("/")
        }
        cipherRoutes(CipherService())
    }
}

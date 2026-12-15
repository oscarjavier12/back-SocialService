package plugins

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.auth0.jwt.exceptions.JWTVerificationException
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.web.AuthenticationEntryPoint
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher
import org.springframework.web.cors.CorsConfiguration
import org.springframework.web.cors.CorsConfigurationSource
import org.springframework.web.cors.UrlBasedCorsConfigurationSource
import org.springframework.web.filter.OncePerRequestFilter

@Configuration
@EnableWebSecurity
class SecurityConfig(
    @Value("\${jwt.secret}") private val jwtSecret: String,
    @Value("\${jwt.issuer:ktor-api}") private val jwtIssuer: String,
    @Value("\${jwt.audience:ktor-audience}") private val jwtAudience: String,
) {

    @Bean
    fun securityFilterChain(http: HttpSecurity): SecurityFilterChain {
        val unauthorizedEntryPoint = AuthenticationEntryPoint { _, response, _ ->
            writeUnauthorizedJson(response)
        }

        http
            .csrf { it.disable() }
            .cors { it.configurationSource(corsConfigurationSource()) }
            .httpBasic { it.disable() }
            .formLogin { it.disable() }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .exceptionHandling { it.authenticationEntryPoint(unauthorizedEntryPoint) }
            .authorizeHttpRequests { auth ->
                auth
                    .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                    .requestMatchers(
                        HttpMethod.GET,
                        "/programas_internas/*/pdf",
                        "/programas_externas/*/pdf"
                    ).authenticated()
                    .requestMatchers(HttpMethod.GET, "/**").permitAll()
                    .requestMatchers(HttpMethod.POST, "/auth/login").permitAll()
                    .requestMatchers(
                        HttpMethod.POST,
                        "/instancias_internas",
                        "/instancias_internas/**",
                        "/instancias_externas",
                        "/instancias_externas/**",
                        "/programas_internas",
                        "/programas_internas/**",
                        "/programas_externas",
                        "/programas_externas/**"
                    ).authenticated()
                    .requestMatchers(
                        HttpMethod.PATCH,
                        "/instancias_internas/**",
                        "/instancias_externas/**",
                        "/programas_internas/**",
                        "/programas_externas/**"
                    ).authenticated()
                    .requestMatchers(
                        HttpMethod.DELETE,
                        "/instancias_internas/**",
                        "/instancias_externas/**",
                        "/programas_internas/**",
                        "/programas_externas/**"
                    ).authenticated()
                    .anyRequest().permitAll()
            }
            .addFilterBefore(jwtAuthenticationFilter(), UsernamePasswordAuthenticationFilter::class.java)

        return http.build()
    }

    private fun jwtAuthenticationFilter(): OncePerRequestFilter {
        val verifier = JWT.require(Algorithm.HMAC256(jwtSecret))
            .withAudience(jwtAudience)
            .withIssuer(jwtIssuer)
            .build()

        val protectedGetMatchers = listOf(
            PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.GET, "/programas_internas/*/pdf"),
            PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.GET, "/programas_externas/*/pdf")
        )

        return object : OncePerRequestFilter() {
            override fun shouldNotFilter(request: HttpServletRequest): Boolean {
                if (request.method.equals(HttpMethod.OPTIONS.name(), ignoreCase = true)) return true
                if (request.method.equals(HttpMethod.POST.name(), ignoreCase = true) &&
                    (request.servletPath == "/auth/login" || request.requestURI == "/auth/login")
                ) {
                    return true
                }
                if (request.method.equals(HttpMethod.GET.name(), ignoreCase = true)) {
                    // Only filter GET endpoints that require authentication; public GET routes ignore invalid tokens.
                    return protectedGetMatchers.none { it.matches(request) }
                }
                return false
            }

            override fun doFilterInternal(
                request: HttpServletRequest,
                response: HttpServletResponse,
                filterChain: FilterChain
            ) {
                val authHeader = request.getHeader("Authorization")
                if (authHeader != null && authHeader.startsWith("Bearer ", ignoreCase = true)) {
                    val token = authHeader.substring(7).trim()
                    try {
                        val decoded = verifier.verify(token)
                        val userId = decoded.getClaim("userId").asString()
                        if (!userId.isNullOrBlank()) {
                            val rol = decoded.getClaim("rol").asString() ?: "usuario"
                            val authorities = listOf(SimpleGrantedAuthority("ROLE_${rol.uppercase()}"))
                            val auth = UsernamePasswordAuthenticationToken(userId, null, authorities)
                            SecurityContextHolder.getContext().authentication = auth
                        }
                    } catch (_: JWTVerificationException) {
                        SecurityContextHolder.clearContext()
                        writeUnauthorizedJson(response)
                        return
                    }
                }
                filterChain.doFilter(request, response)
            }
        }
    }

    @Bean
    fun corsConfigurationSource(): CorsConfigurationSource {
        val config = CorsConfiguration().apply {
            allowedOrigins = listOf(
                "https://mireparto.online",
                "http://localhost:4200",
                "https://sitvogest.mireparto.online"
            )
            allowedMethods = listOf("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
            allowedHeaders = listOf("Content-Type", "Authorization")
            exposedHeaders = listOf("Content-Disposition")
            allowCredentials = true
        }
        return UrlBasedCorsConfigurationSource().apply {
            registerCorsConfiguration("/**", config)
        }
    }

    private fun writeUnauthorizedJson(response: HttpServletResponse) {
        response.status = HttpStatus.UNAUTHORIZED.value()
        response.contentType = MediaType.APPLICATION_JSON_VALUE
        response.characterEncoding = "UTF-8"
        response.writer.write("""{"error":"Token inválido o expirado"}""")
    }
}

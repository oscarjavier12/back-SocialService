package com.example.backsocialservice

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication(scanBasePackages = ["com.example.backsocialservice", "config", "plugins", "controllers", "repositories"])
class BackSocialServiceApplication

fun main(args: Array<String>) {
    runApplication<BackSocialServiceApplication>(*args)
}

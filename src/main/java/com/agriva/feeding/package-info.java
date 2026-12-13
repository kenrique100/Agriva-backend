@org.springframework.modulith.ApplicationModule(
        displayName = "Feeding",
        allowedDependencies = {
                "shared",
                "identity",
                "personnel",
                "finance :: api",
                "finance :: kafka",
                "finance :: dto-request"
        }
)
package com.agriva.feeding;
package com.wanyue.app;

import com.wanyue.user.controller.TeacherAccessController;
import com.wanyue.user.controller.TeacherAuthAdminController;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@SpringBootApplication
@ComponentScan(
        basePackages = {
                "com.wanyue.admin",
                "com.wanyue.auth",
                "com.wanyue.common",
                "com.wanyue.course",
                "com.wanyue.interaction",
                "com.wanyue.learn",
                "com.wanyue.live",
                "com.wanyue.order",
                "com.wanyue.pay",
                "com.wanyue.user"
        },
        excludeFilters = {
                @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = TeacherAccessController.class),
                @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = TeacherAuthAdminController.class)
        }
)
public class AppServerApplication {
    public static void main(String[] args) {
        SpringApplication.run(AppServerApplication.class, args);
    }
}

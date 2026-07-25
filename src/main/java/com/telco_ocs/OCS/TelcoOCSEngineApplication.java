package com.telco_ocs.OCS;

import com.telco_ocs.OCS.kafka.KafkaMessageReceiver;
import com.telco_ocs.OCS.services.impl.CacheConfigServiceImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;

import javax.annotation.PostConstruct;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@SpringBootApplication(
        exclude = {
                net.devh.boot.grpc.server.autoconfigure.GrpcServerSecurityAutoConfiguration.class
        }
)
@EnableDiscoveryClient
@EnableScheduling
//@EnableGlobalMethodSecurity(prePostEnabled = true)
@EnableCaching
@EnableFeignClients
public class TelcoOCSEngineApplication {
	@Autowired
	private CacheConfigServiceImpl cacheConfigService;

	@Autowired
	KafkaMessageReceiver kafkaMessageReceiver;

	public static void main(String[] args) {
		SpringApplication.run(TelcoOCSEngineApplication.class, args);
		System.out.println("************************OCS Engine Started Successfully********************************");
	}

	@PostConstruct
	public void init() {
		// Reload cache
//		cacheConfigService.reloadCache();
		// Use ExecutorService to manage the thread pool
		ExecutorService executorService = Executors.newSingleThreadExecutor();
		executorService.submit(kafkaMessageReceiver);
	}
}

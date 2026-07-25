package com.telco_ocs.OCS.services;


import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name="spring.enable.scheduling")
public class RadiusScheduler {

//	@Scheduled(cron = "${scheduling.job.cron}")
//	public void run() {
//		final Logger log = LoggerFactory.getLogger(RadiusScheduler.class);
//		log.debug("***** TELCO RadiusScheduler Starting *****");
//		// usecases
//		log.debug("***** TELCO RadiusSchedulerr End *****");
//	}
}

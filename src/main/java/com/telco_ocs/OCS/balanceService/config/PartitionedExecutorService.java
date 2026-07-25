package com.telco_ocs.OCS.balanceService.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import javax.annotation.PreDestroy;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

@Component
@Slf4j
public class PartitionedExecutorService {

    @Value("${balance.executor.partitions:16}")
    private int numPartitions;

    private ExecutorService[] partitionedExecutors;

    @PostConstruct
    public void init() {
        partitionedExecutors = new ExecutorService[numPartitions];
        for (int i = 0; i < numPartitions; i++) {
            final int partition = i;
            ThreadFactory factory = new ThreadFactory() {
                private final AtomicInteger count = new AtomicInteger(0);
                @Override
                public Thread newThread(Runnable r) {
                    Thread t = new Thread(r, "BalancePartition-" + partition + "-" + count.incrementAndGet());
                    t.setDaemon(false);
                    return t;
                }
            };
            partitionedExecutors[i] = Executors.newSingleThreadExecutor(factory);
        }
        log.info("Initialized {} partitioned executors for balance operations", numPartitions);
    }

    public void submit(String customerId, Runnable task) {
        int partition = Math.abs(customerId.hashCode() % numPartitions);
        partitionedExecutors[partition].submit(task);
    }

    public <T> T submitAndWait(String customerId, java.util.concurrent.Callable<T> task) throws Exception {
        int partition = Math.abs(customerId.hashCode() % numPartitions);
        return partitionedExecutors[partition].submit(task).get();
    }

    @PreDestroy
    public void shutdown() {
        for (ExecutorService executor : partitionedExecutors) {
            executor.shutdown();
        }
        log.info("Partitioned executors shut down");
    }
}

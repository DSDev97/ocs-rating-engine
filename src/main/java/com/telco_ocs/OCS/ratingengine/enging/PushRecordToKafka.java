package com.telco_ocs.OCS.ratingengine.enging;

import com.telco_ocs.OCS.ratingengine.model.RatedRecord;
import com.telco_ocs.OCS.ratingengine.model.RatedRecordDistribution;
import com.telco_ocs.OCS.ratingengine.registry.RatedRecordDistributionRegistry;
import com.telco_ocs.OCS.utils.ApplicationContextProvider;
import org.apache.kafka.clients.producer.Callback;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class PushRecordToKafka {

    @Autowired
    private RatedRecordDistributionRegistry recordDistributionRegistry;
// @Autowired
//    private KafkaProducer<String, RatedRecord> kafkaProducer;

    public void pushRecordToActiveTopics(RatedRecord ratedRecord){
        KafkaProducer<String, RatedRecord> kafkaProducer = ApplicationContextProvider.getApplicationContext().getBean("kafkaRatedRecordProducer", KafkaProducer.class);

        List<RatedRecordDistribution> all =
                recordDistributionRegistry.getAll();

        for (RatedRecordDistribution ratedRecordDistribution : all) {
            if(ratedRecordDistribution.isEnabled()){
                ProducerRecord<String, RatedRecord> record = new ProducerRecord<>(ratedRecordDistribution.getKafkaTopicName(), ratedRecordDistribution.getKey(), ratedRecord);

                kafkaProducer.send(record, new Callback() {
                    @Override
                    public void onCompletion(RecordMetadata metadata, Exception exception) {
                        if (exception != null) {
                            exception.printStackTrace();
                        } else {
//                            log.debug("::::::::::Data send successfully on topic :::::::::: " + metadata.topic() + " With partition : " + metadata.partition() + "Number of offset : " + metadata.offset());
                        }
                    }
                });
            }
        }
    }
}

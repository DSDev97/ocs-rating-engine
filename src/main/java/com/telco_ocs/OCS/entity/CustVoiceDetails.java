package com.telco_ocs.OCS.entity;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import org.javers.core.metamodel.annotation.DiffIgnore;

import javax.persistence.*;
import java.math.BigDecimal;


@Entity
@Data
@Table(name = "tblcustvoicedtls")
@JsonIgnoreProperties(ignoreUnknown = true)
public class CustVoiceDetails extends Auditable {

    public CustVoiceDetails() {
    }

    @Id
    @DiffIgnore
    @Column(name = "voicedtlsid", nullable = false)
    private Long id;

    @DiffIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "custid", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Customers customer;

    @DiffIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "planid", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private PostpaidPlan postpaidPlan;

    @DiffIgnore
    @ManyToOne(fetch = FetchType.LAZY, cascade = CascadeType.MERGE)
    @JoinColumn(name = "custpackageid")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private CustPlanMappping custPlanMappping;

    @Column(name = "voicetype", length = 50)
    private String voiceType;

    @Column(name = "totalvoice", precision = 20, scale = 4)
    private BigDecimal totalVoice = BigDecimal.ZERO;

    @Column(name = "usedvoice", precision = 20, scale = 4)
    private BigDecimal usedVoice = BigDecimal.ZERO;

    @Column(name = "rate_package_group_id")
    private Long ratePackageGroupId;

    public CustVoiceDetails(CustVoiceDetails custVoiceDetails) {
        this.id = custVoiceDetails.getId();
        this.customer = custVoiceDetails.getCustomer();
        this.postpaidPlan = custVoiceDetails.getPostpaidPlan();
        this.custPlanMappping = custVoiceDetails.getCustPlanMappping();
        this.voiceType = custVoiceDetails.getVoiceType();
        this.totalVoice = custVoiceDetails.getTotalVoice();
        this.usedVoice = custVoiceDetails.getUsedVoice();
        this.ratePackageGroupId = custVoiceDetails.getRatePackageGroupId();

        super.setCreatedBy(custVoiceDetails.getCreatedBy());
        super.setCreatedOn(custVoiceDetails.getCreatedOn());
//        super.setCreatedById(custVoiceDetails.getCreatedById());
//        super.setLastModifiedById(custVoiceDetails.getLastModifiedById());
        super.setLastModifiedBy(custVoiceDetails.getLastModifiedBy());
        super.setLastModifiedOn(custVoiceDetails.getLastModifiedOn());
    }

}

package com.telco_ocs.OCS.entity;

import com.fasterxml.jackson.annotation.JsonBackReference;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import org.javers.core.metamodel.annotation.DiffIgnore;

import javax.persistence.*;

@Data
@Entity
@Table(name = "tblmplangroupmapping")
public class PlanGroupMapping extends Auditable{
    @Id
//    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "plangroupmappingid")
    private Integer planGroupMappingId;

    @ManyToOne
    @JoinColumn(name = "planid", referencedColumnName = "POSTPAIDPLANID")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private PostpaidPlan plan;

    @Column(nullable = false, length = 40)
    private String service;

    @JsonBackReference
    @ManyToOne
    @JoinColumn(name = "plangroupid", referencedColumnName = "plangroupid")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private PlanGroup planGroup;

    @Column(name = "is_deleted")
    private Boolean isDelete = false;;

    @DiffIgnore
    @Column(name= "MVNOID")
    private Integer mvnoId;

    @Transient
    private Double validity;

    @Column(name= "newofferprice")
    private Double newofferprice;

    @Transient
    @DiffIgnore
    private Long planId;

    @Transient
    @DiffIgnore
    private Integer planGroupId;


    @Override
    public String toString() {
        return "PlanGroupMapping{" +
                "planGroupMappingId=" + planGroupMappingId +
                ", service='" + service + '\'' +
                ", isDelete=" + isDelete +
                ", mvnoId=" + mvnoId +
                ", validity=" + validity +
                ", newofferprice=" + newofferprice +
                '}';
    }

    public PlanGroupMapping() {
    }

    public PlanGroupMapping(PlanGroupMapping planGroupMapping){
        this.planGroupMappingId = planGroupMapping.getPlanGroupMappingId();
        this.plan = planGroupMapping.getPlan();
        this.service = planGroupMapping.getService();
        this.planGroup = planGroupMapping.getPlanGroup();
        this.isDelete = planGroupMapping.getIsDelete();
        this.mvnoId = planGroupMapping.getMvnoId();
        this.validity = planGroupMapping.getValidity();
        this.newofferprice = planGroupMapping.getNewofferprice();
        this.planId = planGroupMapping.getPlanId();
        this.planGroupId = planGroupMapping.getPlanGroupId();
    }

    public Long getPlanId() {
        if(plan!=null){
            this.planId = Long.valueOf(this.plan.getId());
        }
        return planId;
    }
}

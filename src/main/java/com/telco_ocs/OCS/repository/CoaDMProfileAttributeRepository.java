package com.telco_ocs.OCS.repository;

import com.telco_ocs.OCS.entity.CoaDMProfileAttribute;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.querydsl.QuerydslPredicateExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CoaDMProfileAttributeRepository extends JpaRepository<CoaDMProfileAttribute, Long>,QuerydslPredicateExecutor<CoaDMProfileAttribute> {
    List<CoaDMProfileAttribute> findCoaDMProfileAttributeByCoaDMProfileId(Long coaDMProfileId);
}

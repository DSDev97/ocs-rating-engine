package com.telco_ocs.OCS.repository;

import com.telco_ocs.OCS.entity.CustReplyItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CustReplyItemRepository extends JpaRepository<CustReplyItem, Integer> {
}

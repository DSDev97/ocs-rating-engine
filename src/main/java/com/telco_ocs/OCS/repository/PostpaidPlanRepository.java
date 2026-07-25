package com.telco_ocs.OCS.repository;

import com.telco_ocs.OCS.entity.PostpaidPlan;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.querydsl.QuerydslPredicateExecutor;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.Set;

@Repository
public interface PostpaidPlanRepository extends JpaRepository<PostpaidPlan, Integer>, QuerydslPredicateExecutor<PostpaidPlan> {

    @Query("select t.maxconcurrentsession from PostpaidPlan t where t.id IN :planIds order by t.maxconcurrentsession desc")
    List<String> getMaxconcurrentSessionByPlanIds(@Param("planIds") Set<Integer> planIds);

    PostpaidPlan findAllByNameContainsIgnoreCase(String name);

    PostpaidPlan findByNameIgnoreCase(String name);
    PostpaidPlan findAllByNameEqualsIgnoreCase(String name);
    PostpaidPlan findAllByNameEqualsIgnoreCaseAndIsDeleteFalse(String name);
    PostpaidPlan findByPlanGroupAndQuotatype(String planGroup, String quotatype);

    @Query("SELECT p.name, p.planGroup FROM PostpaidPlan p WHERE p.id = :planId")
    Object[] findPostpaidPlanById(@Param("planId") Integer planId);

    @Query("SELECT p.id FROM PostpaidPlan p WHERE p.packageGroupId = :packageGroupId")
    List<Long> findAllByGroupId(@Param("packageGroupId") Long packageGroupId);

    @Modifying
    @Query("UPDATE PostpaidPlan p SET p.packageGroupId = null WHERE p.id in (:id)")
    void nullifyGroupIdByGroupId(@Param("id") List<Long> id);

    @Query(value = "SELECT * FROM tblmpostpaidplan WHERE POSTPAIDPLANID = :id", nativeQuery = true)
    PostpaidPlan findByPlanId(@Param("id") Long id);

}

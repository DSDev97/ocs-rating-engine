package com.telco_ocs.OCS.services;

import java.util.List;

import com.telco_ocs.OCS.entity.DictionaryAttribute;
import com.telco_ocs.OCS.helper.DictionaryAttributeDto;
import com.telco_ocs.OCS.helper.UpdateDictionaryAttributeDto;

public interface DictionaryAttributeService {

	List<DictionaryAttribute> findAllDictionaryAttributes(Integer mvnoId);
	List<DictionaryAttribute> findByName(String name, Integer mvnoId);
	DictionaryAttribute saveDictionaryAttribute(DictionaryAttributeDto dictionaryAttribute, Integer mvnoId);
	DictionaryAttribute updateDictionaryAttribute(UpdateDictionaryAttributeDto dictionaryAttribute, Integer mvnoId);
	void deleteDictionaryAttribute(Long id, Integer mvnoId);
	DictionaryAttribute findDictionaryAttributeById(Long id, Integer mvnoId);
	List<DictionaryAttribute> findByDictionaryId(Long id, Integer mvnoId);
	List<String> getAttributeCategories();
	List<DictionaryAttribute> searchDictionaryAttribute(String name,Long dictionaryId, Integer mvnoId);
}

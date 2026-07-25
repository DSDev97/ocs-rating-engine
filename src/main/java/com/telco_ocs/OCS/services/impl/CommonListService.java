package com.telco_ocs.OCS.services.impl;

import com.telco_ocs.OCS.dto.CommonListDTO;
import com.telco_ocs.OCS.ratingengine.constants.TypeConstants;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class CommonListService {

    List<CommonListDTO> getCommonListByType(String constants){
        ArrayList<CommonListDTO> commonListDTO = new ArrayList<>();
        switch (constants){

            case TypeConstants.QUOTA_TYPE_DATA :
                commonListDTO = new ArrayList<>();
            break;

            case TypeConstants.QUOTA_TYPE_SMS :
                commonListDTO = new ArrayList<>();
            break;

            case TypeConstants.QUOTA_TYPE_TIME :
                commonListDTO = new ArrayList<>();
            break;

            default:
                commonListDTO = new ArrayList<>();
            break;
        }

        return commonListDTO;
    }
}

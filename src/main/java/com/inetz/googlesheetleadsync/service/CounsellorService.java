
package com.inetz.googlesheetleadsync.service;

import com.inetz.googlesheetleadsync.model.CounsellorModel;
import java.util.List;

public interface CounsellorService {

    CounsellorModel createCounsellor(CounsellorModel model);
    List<CounsellorModel> getAllCounsellors();
    CounsellorModel getCounsellorById(Long id);

    CounsellorModel updateCounsellor(
        Long id, CounsellorModel model
    );

    void deleteCounsellor(Long id);
}

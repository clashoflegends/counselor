package control.services;

import java.util.ArrayList;
import java.util.List;
import model.ComandoDetail;

/** Validate the shape of saved orders before notifying any forecast observers. */
public final class OrderImport {
    private OrderImport() { }

    static boolean missingRecruitParameters(ComandoDetail detail) {
        String code = detail.getOrdemCodigo();
        // A blank quantity means maximum. A missing troop slot means a truncated order.
        return ("411".equals(code) || "413".equals(code))
                && (detail.getParametroId() == null || detail.getParametroId().size() < 2);
    }

    public static List<ComandoDetail> localOrders(List<ComandoDetail> orders, List<String> errors) {
        List<ComandoDetail> valid = new ArrayList<>();
        for (ComandoDetail detail : orders) {
            if (missingRecruitParameters(detail)) errors.add(detail.getOrdemDisplay());
            else valid.add(detail);
        }
        return valid;
    }
}

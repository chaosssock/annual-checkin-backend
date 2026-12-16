package com.annual.checkin.common.vo;

import lombok.Data;

/** 大屏轮询降级结果：无变更时 changed=false、state=null。 */
@Data
public class PollResultVO {
    private boolean changed;
    private ScreenStateVO state;
    public static PollResultVO unchanged() {
        PollResultVO v = new PollResultVO();
        v.setChanged(false);
        return v;
    }
    public static PollResultVO changed(ScreenStateVO s) {
        PollResultVO v = new PollResultVO();
        v.setChanged(true);
        v.setState(s);
        return v;
    }
}

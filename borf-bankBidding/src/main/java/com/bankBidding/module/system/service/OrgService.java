package com.bankBidding.module.system.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bankBidding.common.BizException;
import com.bankBidding.common.ErrorCode;
import com.bankBidding.module.system.entity.Org;
import com.bankBidding.module.system.entity.SeasonOrg;
import com.bankBidding.module.system.mapper.OrgMapper;
import com.bankBidding.module.system.mapper.SeasonOrgMapper;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class OrgService {

    private final OrgMapper orgMapper;
    private final SeasonOrgMapper seasonOrgMapper;

    public OrgService(OrgMapper orgMapper, SeasonOrgMapper seasonOrgMapper) {
        this.orgMapper = orgMapper;
        this.seasonOrgMapper = seasonOrgMapper;
    }

    /**
     * 行社统一顺序：类别 A→B→C，同类别再按机构编码。
     * 机构维护列表、目标分配行、榜单都按这个顺序展示。
     */
    public static int compareByClassAndCode(Org a, Org b) {
        String ca = a.getOrgClass() == null ? "" : a.getOrgClass();
        String cb = b.getOrgClass() == null ? "" : b.getOrgClass();
        int c = ca.compareTo(cb);
        if (c != 0) {
            return c;
        }
        String oa = a.getOrgCode() == null ? "" : a.getOrgCode();
        String ob = b.getOrgCode() == null ? "" : b.getOrgCode();
        return oa.compareTo(ob);
    }

    public List<Org> all() {
        return orgMapper.selectList(Wrappers.<Org>lambdaQuery()
                .orderByAsc(Org::getOrgClass).orderByAsc(Org::getOrgCode));
    }

    public Map<Long, Org> allMap() {
        Map<Long, Org> map = new LinkedHashMap<>();
        for (Org org : all()) {
            map.put(org.getId(), org);
        }
        return map;
    }

    /**
     * 赛季参与行社。若该赛季尚未配置参与行社（新赛季），退回全部机构，
     * 避免配置中途把全行榜单清空。
     */
    public List<Org> participating(Long seasonId) {
        if (seasonId == null) {
            return all();
        }
        List<SeasonOrg> list = seasonOrgMapper.selectList(Wrappers.<SeasonOrg>lambdaQuery()
                .eq(SeasonOrg::getSeasonId, seasonId)
                .orderByAsc(SeasonOrg::getSort));
        if (list.isEmpty()) {
            return all();
        }
        Map<Long, Org> all = new HashMap<>();
        for (Org org : all()) {
            all.put(org.getId(), org);
        }
        List<Org> out = new ArrayList<>();
        for (SeasonOrg so : list) {
            Org org = all.get(so.getOrgId());
            if (org != null) {
                out.add(org);
            }
        }
        out.sort(OrgService::compareByClassAndCode);
        return out;
    }

    public Map<Long, Org> participatingMap(Long seasonId) {
        Map<Long, Org> map = new LinkedHashMap<>();
        for (Org org : participating(seasonId)) {
            map.put(org.getId(), org);
        }
        return map;
    }

    public Org byId(Long id) {
        if (id == null) {
            throw new BizException(ErrorCode.NOT_FOUND.code(), "该账号尚未绑定行社，请联系总行在「机构维护」配置后绑定");
        }
        Org org = orgMapper.selectById(id);
        if (org == null) {
            throw new BizException(ErrorCode.NOT_FOUND.code(), "机构不存在");
        }
        return org;
    }
}
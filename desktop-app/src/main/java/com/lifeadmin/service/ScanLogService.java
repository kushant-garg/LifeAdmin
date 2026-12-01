package com.lifeadmin.service;

import com.lifeadmin.dao.ScanLogDao;
import com.lifeadmin.model.Role;
import com.lifeadmin.model.User;

import java.util.List;

/**
 * The scan history. Every scan is written by ScanService (through its
 * listener); only authorities can read the history.
 */
public class ScanLogService implements ScanService.ScanListener {

    public static final int HISTORY_LIMIT = 200;

    private final ScanLogDao dao;
    private final Session session;

    public ScanLogService(ScanLogDao dao, Session session) {
        this.dao = dao;
        this.session = session;
    }

    /** Records one scan (called by ScanService after every check). */
    @Override
    public void scanned(User scanner, ScanService.ScanResult result) {
        dao.insert(scanner.getId(), result.studentId(), result.scannedAt(), result.status().name());
    }

    /**
     * The latest scans, newest first.
     *
     * @param onlyMine only the logged-in authority's own scans
     */
    public List<ScanLogDao.Entry> history(boolean onlyMine) {
        User me = session.require(Role.AUTHORITY);
        return dao.recent(onlyMine ? me.getId() : null, HISTORY_LIMIT);
    }
}

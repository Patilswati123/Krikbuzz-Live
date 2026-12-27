package com.krikbuzz.repository;

import com.krikbuzz.entity.Ball;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface BallRepository extends JpaRepository<Ball, Long> {

    @Query("SELECT b FROM Ball b JOIN FETCH b.match WHERE b.match.id = :matchId AND b.seq > :since ORDER BY b.seq ASC")
    List<Ball> findByMatchIdAndSeqGreaterThanOrderBySeqAsc(@Param("matchId") String matchId, @Param("since") int since);

    @Query("SELECT b FROM Ball b JOIN FETCH b.match WHERE b.id = :id")
    Optional<Ball> findByIdWithMatch(@Param("id") Long id);

    List<Ball> findByMatchIdOrderBySeqDesc(String matchId, Pageable pageable);

    List<Ball> findByMatchIdAndInningsNumberOrderBySeqAsc(String matchId, int inningsNumber);

    List<Ball> findByMatchIdAndInningsNumberAndOverNumberOrderBySeqAsc(String matchId, int inningsNumber, int overNumber);

    List<Ball> findByMatchIdOrderBySeqAsc(String matchId);

    Optional<Ball> findTopByMatchIdOrderBySeqDesc(String matchId);

    @Query("SELECT COALESCE(MAX(b.seq), 0) FROM Ball b WHERE b.match.id = :matchId")
    int findMaxSeqByMatchId(@Param("matchId") String matchId);

    @Query("SELECT COALESCE(SUM(b.totalRuns), 0) FROM Ball b WHERE b.match.id = :matchId AND b.inningsNumber = :inningsNumber AND b.overNumber = :overNumber")
    int sumRunsInOver(@Param("matchId") String matchId,
                      @Param("inningsNumber") int inningsNumber,
                      @Param("overNumber") int overNumber);

    void deleteByMatchId(String matchId);
}

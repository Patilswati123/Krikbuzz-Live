package com.krikbuzz.repository;

import com.krikbuzz.entity.Prediction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface PredictionRepository extends JpaRepository<Prediction, Long> {

    Optional<Prediction> findByUserIdAndMatchIdAndInningsNumberAndOverNumber(
            Long userId, String matchId, int inningsNumber, int overNumber);

    boolean existsByUserIdAndMatchIdAndInningsNumberAndOverNumber(
            Long userId, String matchId, int inningsNumber, int overNumber);

    List<Prediction> findByMatchIdAndInningsNumberAndOverNumberAndScoredFalse(
            String matchId, int inningsNumber, int overNumber);

    List<Prediction> findByMatchIdAndUserIdOrderByInningsNumberAscOverNumberAsc(String matchId, Long userId);

    @Query("""
            SELECT p.user.id, p.user.name,
                   COALESCE(SUM(p.points), 0),
                   COALESCE(SUM(CASE WHEN p.correct = true THEN 1 ELSE 0 END), 0),
                   COUNT(p.id)
            FROM Prediction p
            WHERE p.match.id = :matchId AND p.scored = true
            GROUP BY p.user.id, p.user.name
            ORDER BY COALESCE(SUM(p.points), 0) DESC,
                     COALESCE(SUM(CASE WHEN p.correct = true THEN 1 ELSE 0 END), 0) DESC,
                     p.user.name ASC
            """)
    List<Object[]> findLeaderboardRows(@Param("matchId") String matchId);

    void deleteByMatchId(String matchId);
}

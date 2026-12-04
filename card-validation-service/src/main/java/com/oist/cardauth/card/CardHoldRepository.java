package com.oist.cardauth.card;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CardHoldRepository extends JpaRepository<CardHold, Long> {

    Optional<CardHold> findByTxnId(String txnId);
}

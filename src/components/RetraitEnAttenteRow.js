// ==============================================================
// RetraitEnAttenteRow.js - LEIB
// Une ligne de retrait à valider par l'admin.
// Flux : 1) "Composer le dépôt" ouvre le composeur avec le code Moov déjà rempli
//        2) tu valides avec TON PIN sur l'écran Moov (le PIN n'est jamais dans l'app)
//        3) tu reviens ici et tu appuies sur "Approuver" (après confirmation).
// ==============================================================

import React, { useState, useEffect } from 'react';
import {
  View,
  Text,
  TouchableOpacity,
  StyleSheet,
  ActivityIndicator,
  Alert,
  Linking,
} from 'react-native';
import { COLORS } from '../config/colors';
import { approuverRetrait } from '../services/adminService';
import { databases, DB_ID, COLLECTIONS } from '../config/appwrite';

// "+229 01 97 12 34 56" -> "0197123456" ; null si ce n'est pas 8 ou 10 chiffres
function normaliserNumero(brut) {
  let d = String(brut || '').replace(/\D/g, '');
  if (d.startsWith('00229')) d = d.slice(5);
  else if (d.startsWith('229') && d.length > 10) d = d.slice(3);
  return d.length === 8 || d.length === 10 ? d : null;
}

export default function RetraitEnAttenteRow({ retrait, onApprouve }) {
  const [enCours, setEnCours] = useState(false);
  const [numero, setNumero] = useState(null);
  const [numeroCharge, setNumeroCharge] = useState(false);

  // Numéro Moov du créateur : d'abord sur la demande, sinon dans son profil.
  useEffect(() => {
    let actif = true;
    (async () => {
      let n = normaliserNumero(retrait.numeroMomo || retrait.numero || retrait.telephone);
      if (!n && retrait.payeurId) {
        try {
          const u = await databases.getDocument(DB_ID, COLLECTIONS.USERS, retrait.payeurId);
          n = normaliserNumero(u.momoNumber || u.telephone);
        } catch (e) {
          // profil illisible : on laisse n = null
        }
      }
      if (actif) {
        setNumero(n);
        setNumeroCharge(true);
      }
    })();
    return () => {
      actif = false;
    };
  }, [retrait.payeurId]);

  function composerDepot() {
    if (!numero) {
      Alert.alert('Numéro introuvable', "Je ne trouve pas un numéro Moov valide pour ce créateur. Fais le dépôt à la main.");
      return;
    }
    const operateur = String(retrait.operateur || 'moov').toLowerCase();
    if (operateur !== 'moov') {
      Alert.alert('Pas Moov', "Ce retrait n'est pas sur Moov Money. Fais le dépôt à la main.");
      return;
    }
    // Code de DÉPÔT du flyer Moov : *811*1*1*1*numéro*numéro*montant#  (# doit être encodé)
    const code = `*811*1*1*1*${numero}*${numero}*${retrait.montant}#`;
    Linking.openURL('tel:' + encodeURIComponent(code)).catch(() =>
      Alert.alert('Erreur', "Impossible d'ouvrir le composeur.")
    );
  }

  function demanderConfirmation() {
    Alert.alert(
      'Confirmer le retrait',
      `Approuve seulement si tu as déjà déposé ${retrait.montant} F${numero ? ' au ' + numero : ''}.`,
      [
        { text: 'Annuler', style: 'cancel' },
        { text: "Oui, c'est déposé", onPress: handleApprouver },
      ]
    );
  }

  async function handleApprouver() {
    setEnCours(true);
    try {
      await approuverRetrait(retrait.$id);
      onApprouve?.(retrait.$id);
    } catch (error) {
      Alert.alert('Erreur', error.message || "Impossible d'approuver ce retrait.");
    } finally {
      setEnCours(false);
    }
  }

  return (
    <View style={styles.ligne}>
      <View style={styles.gauche}>
        <Text style={styles.montant}>{retrait.montant} F</Text>
        <Text style={styles.info}>Utilisateur : {retrait.payeurId}</Text>
        <Text style={styles.info}>
          Numéro Moov : {numeroCharge ? numero || 'introuvable' : '...'}
        </Text>
        <Text style={styles.date}>
          {new Date(retrait.date).toLocaleDateString('fr-FR', {
            day: '2-digit',
            month: 'short',
            hour: '2-digit',
            minute: '2-digit',
          })}
        </Text>
      </View>
      <View style={styles.droite}>
        <TouchableOpacity style={styles.boutonComposer} onPress={composerDepot}>
          <Text style={styles.boutonComposerTexte}>Composer le dépôt</Text>
        </TouchableOpacity>
        <TouchableOpacity
          style={styles.boutonApprouver}
          onPress={demanderConfirmation}
          disabled={enCours}
        >
          {enCours ? (
            <ActivityIndicator color={COLORS.noirFond} size="small" />
          ) : (
            <Text style={styles.boutonApprouverTexte}>Approuver</Text>
          )}
        </TouchableOpacity>
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  ligne: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    backgroundColor: '#151B2E',
    borderRadius: 12,
    padding: 14,
    marginBottom: 10,
    borderWidth: 1,
    borderColor: COLORS.orFonce,
  },
  gauche: {
    flex: 1,
    marginRight: 10,
  },
  droite: {
    alignItems: 'stretch',
  },
  montant: {
    color: COLORS.orPrincipal,
    fontSize: 16,
    fontWeight: 'bold',
  },
  info: {
    color: COLORS.grisTexte,
    fontSize: 12,
    marginTop: 2,
  },
  date: {
    color: COLORS.grisTexte,
    fontSize: 11,
    marginTop: 2,
  },
  boutonComposer: {
    borderWidth: 1,
    borderColor: COLORS.orFonce,
    borderRadius: 16,
    paddingHorizontal: 14,
    paddingVertical: 8,
    marginBottom: 8,
    alignItems: 'center',
  },
  boutonComposerTexte: {
    color: COLORS.orPrincipal,
    fontWeight: 'bold',
    fontSize: 12,
  },
  boutonApprouver: {
    backgroundColor: COLORS.vertSucces,
    borderRadius: 16,
    paddingHorizontal: 14,
    paddingVertical: 8,
    alignItems: 'center',
  },
  boutonApprouverTexte: {
    color: COLORS.noirFond,
    fontWeight: 'bold',
    fontSize: 12,
  },
});

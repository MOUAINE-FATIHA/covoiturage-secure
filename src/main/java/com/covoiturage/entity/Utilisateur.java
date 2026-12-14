
package com.covoiturage.entity;

import com.covoiturage.enums.Role;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "utilisateurs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Utilisateur {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String motDePasse;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    @Column(nullable = false)
    @Builder.Default
    private boolean actif = true;
  @OneToOne(mappedBy = "utilisateur", fetch = FetchType.LAZY)

    private Conducteur conducteur;

    @OneToOne(mappedBy = "utilisateur", fetch = FetchType.LAZY)
    private Passager passager;

    public Conducteur getConducteur() { return conducteur; }
    public void setConducteur(Conducteur conducteur) { this.conducteur = conducteur; }
    public Passager getPassager() { return passager; }
    public void setPassager(Passager passager) { this.passager = passager; }
}

package org.Cry_Legende.sHKoth;

import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.util.List;
import java.util.UUID;

/**
 * Les quelques rouages du serveur qu'il faut pour montrer une entité à des joueurs sans qu'elle existe dans le monde :
 * paquets d'apparition, de données et de retrait. Tout est cherché une fois, par son nom Mojang. Sur un serveur où un
 * nom manque, {@link #creer()} échoue et le plugin ne montre simplement pas de colonne.
 */
final class Pont {

    private final MethodHandle getHandle, getEntityData, getType, nonDefault, newAdd, newData, newRemove, getConnection, send;
    private final Object immobile;

    private Pont() throws ReflectiveOperationException {
        MethodHandles.Lookup lookup = MethodHandles.lookup();
        String craftBukkit = Bukkit.getServer().getClass().getPackage().getName();

        Method handle = Class.forName(craftBukkit + ".entity.CraftEntity").getMethod("getHandle");
        Class<?> entity = handle.getReturnType();
        getHandle = lookup.unreflect(handle);
        Method entityData = entity.getMethod("getEntityData");
        getEntityData = lookup.unreflect(entityData);
        nonDefault = lookup.unreflect(entityData.getReturnType().getMethod("getNonDefaultValues"));
        Method type = entity.getMethod("getType");
        getType = lookup.unreflect(type);

        ClassLoader serveur = entity.getClassLoader();
        Class<?> vec3 = Class.forName("net.minecraft.world.phys.Vec3", true, serveur);
        immobile = vec3.getField("ZERO").get(null);

        String paquets = "net.minecraft.network.protocol.game.";
        newAdd = lookup.findConstructor(Class.forName(paquets + "ClientboundAddEntityPacket", true, serveur),
                MethodType.methodType(void.class, int.class, UUID.class, double.class, double.class, double.class,
                        float.class, float.class, type.getReturnType(), int.class, vec3, double.class));
        newData = lookup.findConstructor(Class.forName(paquets + "ClientboundSetEntityDataPacket", true, serveur),
                MethodType.methodType(void.class, int.class, List.class));
        newRemove = lookup.findConstructor(Class.forName(paquets + "ClientboundRemoveEntitiesPacket", true, serveur),
                MethodType.methodType(void.class, int[].class));

        Class<?> serverPlayer = Class.forName(craftBukkit + ".entity.CraftPlayer").getMethod("getHandle").getReturnType();
        var connexion = serverPlayer.getField("connection");
        getConnection = lookup.unreflectGetter(connexion);
        send = lookup.unreflect(connexion.getType().getMethod("send",
                Class.forName("net.minecraft.network.protocol.Packet", true, serveur)));
    }

    static Pont creer() throws ReflectiveOperationException {
        return new Pont();
    }

    Object apparition(Entity e, double x, double y, double z) {
        try {
            return newAdd.invoke(e.getEntityId(), e.getUniqueId(), x, y, z, 0f, 0f,
                    getType.invoke(getHandle.invoke(e)), 0, immobile, 0d);
        } catch (Throwable t) {
            throw echec(t);
        }
    }

    /** Tout ce qui distingue l'entité d'une entité neuve, tel qu'elle est réglée à cet instant. */
    Object donnees(Entity e) {
        try {
            return newData.invoke(e.getEntityId(), (List<?>) nonDefault.invoke(getEntityData.invoke(getHandle.invoke(e))));
        } catch (Throwable t) {
            throw echec(t);
        }
    }

    Object retrait(Entity e) {
        try {
            return newRemove.invoke(new int[] {e.getEntityId()});
        } catch (Throwable t) {
            throw echec(t);
        }
    }

    void envoyer(Player joueur, Object paquet) {
        try {
            send.invoke(getConnection.invoke(getHandle.invoke(joueur)), paquet);
        } catch (Throwable t) {
            throw echec(t);
        }
    }

    private static RuntimeException echec(Throwable t) {
        if (t instanceof RuntimeException r) {
            return r;
        }
        if (t instanceof Error err) {
            throw err;
        }
        return new IllegalStateException(t);
    }
}

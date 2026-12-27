package com.uxplima.uxmskyblock.bukkit.bootstrap;

import io.papermc.paper.plugin.loader.PluginClasspathBuilder;
import io.papermc.paper.plugin.loader.PluginLoader;
import io.papermc.paper.plugin.loader.library.impl.MavenLibraryResolver;

import com.uxplima.uxmlib.storage.sql.StorageDrivers;
import org.eclipse.aether.artifact.DefaultArtifact;
import org.eclipse.aether.graph.Dependency;
import org.eclipse.aether.repository.RemoteRepository;

public final class SkyblockLoader implements PluginLoader {

    private static final String REACTOR = "io.projectreactor:reactor-core:3.6.6";
    private static final String JAVALIN = "io.javalin:javalin:6.4.0";

    @Override
    public void classloader(PluginClasspathBuilder classpath) {
        MavenLibraryResolver resolver = new MavenLibraryResolver();
        resolver.addRepository(
                new RemoteRepository.Builder("central", "default", MavenLibraryResolver.MAVEN_CENTRAL_DEFAULT_MIRROR)
                        .build());
        for (String driver : StorageDrivers.coordinates()) {
            resolver.addDependency(new Dependency(new DefaultArtifact(driver), null));
        }
        resolver.addDependency(new Dependency(new DefaultArtifact(REACTOR), null));
        resolver.addDependency(new Dependency(new DefaultArtifact(JAVALIN), null));
        classpath.addLibrary(resolver);
    }
}

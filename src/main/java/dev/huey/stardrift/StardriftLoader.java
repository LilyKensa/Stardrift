package dev.huey.stardrift;

import io.papermc.paper.plugin.loader.PluginClasspathBuilder;
import io.papermc.paper.plugin.loader.PluginLoader;
import io.papermc.paper.plugin.loader.library.impl.MavenLibraryResolver;
import org.eclipse.aether.artifact.DefaultArtifact;
import org.eclipse.aether.graph.Dependency;
import org.eclipse.aether.repository.RemoteRepository;

/** Downloads libraries the server does not ship, since the plugin jar does not contain them. */
public class StardriftLoader implements PluginLoader {

  /** Keep in step with build.gradle.kts. */
  public static final String invUi = "xyz.xenondevs.invui:invui:2.3.2";

  @Override
  public void classloader(PluginClasspathBuilder classpathBuilder) {
    MavenLibraryResolver resolver = new MavenLibraryResolver();
    resolver.addRepository(new RemoteRepository.Builder(
      "xenondevs", "default", "https://repo.xenondevs.xyz/releases").build());
    // InvUI's own dependencies come from Maven Central.
    resolver.addRepository(new RemoteRepository.Builder(
      "central", "default", MavenLibraryResolver.MAVEN_CENTRAL_DEFAULT_MIRROR).build());
    resolver.addDependency(new Dependency(new DefaultArtifact(invUi), null));
    classpathBuilder.addLibrary(resolver);
  }
}

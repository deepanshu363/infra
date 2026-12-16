namespace RadarBackend.Models.Output.Bom
{
    public class AllBuildDependenciesDto : Dto<int>
    {
        public IEnumerable<ArtifactoryDependencyDto> ArtifactoryDependencies { get; set; }
        public IEnumerable<OrbitDependencyDto> OrbitDependencies { get; set; }
        public IEnumerable<OrbitDependencyDto> UpstreamOrbitDependencies { get; set; }
        public IEnumerable<EcmDependencyDto> EcmDependencies { get; set; }
        public IEnumerable<GitCheckoutDto> GitCheckouts { get; set; }

        public override int Identity() => 1;
    }
}

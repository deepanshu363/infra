namespace RadarBackend.Models.Local.BOM.Graph.Groups
{
    /// <summary>
    /// All the available groups for the dependency graph
    /// together with their respective names and colors.
    /// </summary>
    public enum GraphGroup
    {
        [Color("#7cb5ec")]
        [Name("This build")]
        THIS_BUILD,

        [Color("#90ed7d")]
        [Name("Orbit build")]
        ORBIT_BUILD,

        [Color("#f7a35c")]
        [Name("Orbit package")]
        ORBIT_PACKAGE,

        [Color("#8085e9")]
        [Name("eCM build")]
        ECM_BUILD,

        [Color("#f15c80")]
        [Name("eCM package")]
        ECM_PACKAGE,
    }
}

using RadarBackend.Configuration;
using RadarBackend.Repositories;

namespace RadarBackend.Libraries.impl
{
    /// <summary>
    /// Default constructor
    /// </summary>
    /// <param name="repo">The BOM repository</param>
    /// <param name="configuration">The configuration</param>
    public class CompleteGraphHelper(IBomRepository repo, IRadarConfiguration radarConfiguration, IEcmConfiguration ecmConfiguration)
        : GraphHelper(new OrbitGraphHelper(repo, radarConfiguration), new EcmGraphHelper(repo, ecmConfiguration)) { }
}

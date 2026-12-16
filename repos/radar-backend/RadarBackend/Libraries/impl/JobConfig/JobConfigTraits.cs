using RadarBackend.Libraries.impl.JobConfig.Traits;

namespace RadarBackend.Libraries.impl.JobConfig
{
    public class JobConfigTraits : IJobConfigTraits
    {
        public IEnumerable<IJobConfigTrait> Get() =>
            new List<IJobConfigTrait>
            {
                new DiscoveryTrait(),
                new FolderScanTriggerTrait(),
                new ForkPullRequestTrait(),
                new NoTriggerBranchTrait(),
                new OriginPullRequestTrait(),
                new BranchBuildStrategyTrait(),
            };
    }
}

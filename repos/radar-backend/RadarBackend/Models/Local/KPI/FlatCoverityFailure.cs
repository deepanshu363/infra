using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Local.KPI
{
    public class FlatCoverityFailure
    {
        public CoverityFailure Failure { get; set; }
        public CoverityResult Result { get; set; }
    }
}

using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Local.KPI
{
    public class FlatVerdirFailure
    {
        public VerDirFailure Failure { get; set; }
        public VerDirResult Result { get; set; }
    }
}

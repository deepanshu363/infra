namespace RadarBackend.Libraries
{
    public interface IEcmApiHelper
    {
        void UpdateEcmBuildMilestone(string ecmMasterRecordId, string milestone, string comment);
    }
}

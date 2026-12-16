using RadarBackend.Configuration;

namespace RadarBackend.Libraries.impl
{
    public class EcmApiHelper(IApiUtils apiUtils, IEcmConfiguration ecmConfiguration, ILogger<EcmApiHelper> logger) : IEcmApiHelper
    {
        /// <summary>
        /// Uses the ECM URL interface to update the 'Build Status' (Build Milestone) of a Build in ECM
        /// Used to keep 'mock' records in sync in ECM with changes in Orbit/Radar
        /// </summary>
        /// <param name="ecmMasterRecordId">The record ID of the record in ECM</param>
        /// <param name="milestone">The value to update the milestone to</param>
        /// <param name="comment">The comment to include on the update</param>
        public void UpdateEcmBuildMilestone(string ecmMasterRecordId, string milestone, string comment)
        {
            var requestUrl =
                ecmConfiguration.ApiUrl
                + "buildtracker/btsave.asp?login="
                + ecmConfiguration.ApiUsername
                + "&pass="
                + ecmConfiguration.ApiPassword
                + "&UpdateOrInsert=STATUS&MasterID="
                + ecmMasterRecordId
                + "&BuildState="
                + milestone
                + "&Notes="
                + comment
                + "&noauth=1";
            var responseText = apiUtils.UpdateEcm(requestUrl);
            logger.LogInformation($"Response from ecm api: {responseText}");
        }
    }
}

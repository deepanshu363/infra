using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Build
{
    public class BuildStepModel
    {
        /// <summary>
        /// The ID of the build this step relates to
        /// </summary>
        public required int BuildRecordID { get; set; }

        /// <summary>
        /// The name of the step
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string StepName { get; set; }

        /// <summary>
        /// The status of the step
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string StepResult { get; set; }
    }
}

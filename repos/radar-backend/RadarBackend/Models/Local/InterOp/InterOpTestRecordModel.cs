using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.InterOp
{
    /// <summary>
    /// Represents an InterOp test record for a build
    /// </summary>
    public class InterOpTestRecordModel
    {
        /// <summary>
        /// The build record ID related to this test
        /// </summary>
        public required int BuildRecordID { get; set; }

        /// <summary>
        /// The type of test (BVT etc.)
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        [StringLength(100)]
        public required string TestType { get; set; }

        /// <summary>
        /// The platform the test is being run on
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string Platform { get; set; }

        /// <summary>
        /// The architecture of the platform
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string Architecture { get; set; }

        /// <summary>
        /// The URL to the full testing results
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        [StringLength(1000)]
        public required string URL { get; set; }

        /// <summary>
        /// The test suites being executed in this test run
        /// </summary>
        public required IEnumerable<InterOpTestSuiteModel> Suites { get; set; }
    }
}

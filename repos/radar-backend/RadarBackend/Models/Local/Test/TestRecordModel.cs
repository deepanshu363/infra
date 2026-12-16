using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Test
{
    /// <summary>
    /// Represents a test record for a build
    /// </summary>
    public class TestRecordModel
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
        [StringLength(1000)]
        public string? URL { get; set; }

        /// <summary>
        /// The test suites being executed in this test run
        /// </summary>
        public required IEnumerable<TestSuiteModel> Suites { get; set; }

        /// <summary>
        /// The supplied result of this test record
        /// </summary>
        public string? Result { get; set; }
    }
}

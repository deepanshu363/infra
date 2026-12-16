using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Local.Test
{
    /// <summary>
    /// This class represents a row in a database join between
    /// the TestRecord, TestSuite and TestCaseResult tables.
    /// </summary>
    public class FlatTestRecord
    {
        public required TestRecord TestRecord { get; set; }
        public TestSuite? TestSuite { get; set; }
        public TestCaseResult? TestCaseResult { get; set; }
    }
}

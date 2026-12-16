using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Local.InterOp
{
    /// <summary>
    /// This class represents a row in a database join between
    /// the InterOpTestRecord, InterOpTestSuite tables.
    /// </summary>
    public class FlatInterOpTestRecord
    {
        public InterOpTestRecord TestRecord { get; set; }
        public InterOpTestSuite TestSuite { get; set; }
    }
}

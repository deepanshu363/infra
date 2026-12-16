namespace RadarBackend.Models.Local.Bom
{
    /// <summary>
    /// Represents the lock bom details
    /// </summary>
    public class LockBomModel
    {
        /// <summary>
        /// The build record ID for which the BOM should be locked
        /// </summary>
        public required int BuildRecordId { get; set; }
    }
}

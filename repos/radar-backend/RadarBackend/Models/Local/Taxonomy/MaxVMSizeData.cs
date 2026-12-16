namespace RadarBackend.Models.Local.Taxonomy
{
    /// <summary>
    /// Class to store a MaxVMSize for a product
    /// </summary>
    public class MaxVMSizeData
    {
        public int ProductID { get; set; }

        public required string MaxVMSize { get; set; }
    }
}

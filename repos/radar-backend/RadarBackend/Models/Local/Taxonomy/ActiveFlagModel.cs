using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Taxonomy
{
    /// <summary>
    /// Class to store a ActiveFlag for a product
    /// </summary>
    public class ActiveFlagModel
    {
        public required int ProductID { get; set; }
        public required int Active { get; set; }
    }
}

using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Taxonomy
{
    /// <summary>
    /// Class to store a CanKeepNode for a product
    /// </summary>
    public class CanKeepNodeModel
    {
        public required int ProductID { get; set; }
        public required bool CanKeepNodeOnFailure { get; set; }
    }
}

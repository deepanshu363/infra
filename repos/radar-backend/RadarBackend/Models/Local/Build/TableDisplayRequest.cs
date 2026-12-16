using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Build
{
    public abstract class TableDisplayRequest
    {
        // Sorting
        public required string SortColumn { get; set; }
        public bool SortAscending { get; set; }

        // Searching
        public required List<Filter> Filters { get; set; }

        // Pagination
        public required int Skip { get; set; }
        public required int Take { get; set; }
    }

    public class GetBuildsByComponentModel : TableDisplayRequest
    {
        [Required(AllowEmptyStrings = false)]
        public required string Product { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string Component { get; set; }
    }

    public class GetBuildsByVersionModel : GetBuildsByComponentModel
    {
        [Required(AllowEmptyStrings = false)]
        public required string Version { get; set; }
    }
}

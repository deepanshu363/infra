using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("BuildLog")]
[Index("BuildRecordId", Name = "IX_BuildLog_BuildRecordId")]
[Index("BuildRecordId", "Level", Name = "IX_BuildLog_BuildRecordIdLevel")]
[Index("BuildRecordId", "Type", Name = "IX_BuildLog_BuildRecordIdType")]
[Index("CreatedOn", Name = "IX_BuildLog_CreatedOn")]
public partial class BuildLog
{
    [Key]
    public int Id { get; set; }

    public int BuildRecordId { get; set; }

    [StringLength(50)]
    public string Type { get; set; } = null!;

    [StringLength(50)]
    public string Level { get; set; } = null!;

    [StringLength(50)]
    public string Stage { get; set; } = null!;

    [Column(TypeName = "datetime")]
    public DateTime CreatedOn { get; set; }

    public string Message { get; set; } = null!;

    [StringLength(200)]
    public string Service { get; set; } = null!;

    [ForeignKey("BuildRecordId")]
    [InverseProperty("BuildLogs")]
    public virtual BuildRecord BuildRecord { get; set; } = null!;
}

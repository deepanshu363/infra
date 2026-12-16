using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[PrimaryKey("AppName", "Id")]
[Table("QwietAiScan")]
[Index("BuildRecordId", Name = "IX_QwietAIScan_BuildRecordId")]
[Index("SourceCodeId", Name = "IX_QwietAIScan_SourceCodeId")]
public partial class QwietAiScan
{
    [Key]
    [StringLength(250)]
    public string AppName { get; set; } = null!;

    [Key]
    public int Id { get; set; }

    [StringLength(255)]
    public string? Branch { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime Timestamp { get; set; }

    public string Location { get; set; } = null!;

    public int BuildRecordId { get; set; }

    public int? SourceCodeId { get; set; }

    [ForeignKey("BuildRecordId")]
    [InverseProperty("QwietAiScans")]
    public virtual BuildRecord BuildRecord { get; set; } = null!;

    [ForeignKey("SourceCodeId")]
    [InverseProperty("QwietAiScans")]
    public virtual SourceCode? SourceCode { get; set; }
}

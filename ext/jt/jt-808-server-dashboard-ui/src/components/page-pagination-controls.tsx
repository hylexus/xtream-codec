import {
  Button,
  FieldError,
  Form,
  Input,
  Label,
  ListBox,
  Select,
  TextField,
} from "@heroui/react";
import { useEffect, useState } from "react";

const pageSizeOptions = [10, 20, 50, 100];

type PagePaginationControlsProps = {
  page: number;
  pages: number;
  pageSize: number;
  onPageChange: (page: number) => void;
  onPageSizeChange: (pageSize: number) => void;
};

export function PagePaginationControls({
  page,
  pages,
  pageSize,
  onPageChange,
  onPageSizeChange,
}: PagePaginationControlsProps) {
  const [invalidPage, setInvalidPage] = useState(false);
  const canJump = pages > 1;

  useEffect(() => {
    if (!canJump) setInvalidPage(false);
  }, [canJump]);

  return (
    <div className="ml-auto flex flex-wrap items-center justify-end gap-x-3 gap-y-2">
      <Select
        className="flex-row items-center gap-1.5"
        value={pageSize}
        variant="secondary"
        onChange={(key) => {
          if (key != null) {
            setInvalidPage(false);
            onPageSizeChange(Number(key));
          }
        }}
      >
        <Label className="shrink-0 font-normal text-muted">每页</Label>
        <Select.Trigger className="h-8 min-h-8 items-center py-0">
          <Select.Value className="whitespace-nowrap text-sm" />
          <Select.Indicator />
        </Select.Trigger>
        <Select.Popover placement="top">
          <ListBox>
            {pageSizeOptions.map((size) => (
              <ListBox.Item key={size} id={size} textValue={`${size} 条`}>
                {size} 条
                <ListBox.ItemIndicator />
              </ListBox.Item>
            ))}
          </ListBox>
        </Select.Popover>
      </Select>
      {canJump ? (
        <Form
          className="flex items-start gap-1.5"
          validationBehavior="aria"
          onSubmit={(event) => {
            event.preventDefault();
            const form = event.currentTarget;
            const value = String(new FormData(form).get("page") ?? "").trim();
            const targetPage = Number(value);

            if (
              !/^\d+$/.test(value) ||
              !Number.isSafeInteger(targetPage) ||
              targetPage < 1 ||
              targetPage > pages
            ) {
              setInvalidPage(true);

              return;
            }

            setInvalidPage(false);
            onPageChange(targetPage);
            form.reset();
          }}
        >
          <TextField
            aria-label="目标页码"
            isInvalid={invalidPage}
            name="page"
            variant="secondary"
            onChange={() => setInvalidPage(false)}
          >
            <Input
              className="h-8 w-20 px-2 py-0 text-sm tabular-nums"
              inputMode="numeric"
              placeholder={String(page)}
            />
            <FieldError className="text-xs">
              请输入 1 至 {pages} 的整数页码
            </FieldError>
          </TextField>
          <Button size="sm" type="submit" variant="secondary">
            跳转
          </Button>
        </Form>
      ) : null}
    </div>
  );
}
